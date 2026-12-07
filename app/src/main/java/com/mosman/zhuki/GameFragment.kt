package com.mosman.zhuki

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class GameFragment : Fragment(R.layout.fragment_game) {

    private lateinit var field: FrameLayout
    private lateinit var textScore: TextView
    private lateinit var textTimer: TextView
    private lateinit var textChallenge: TextView
    private lateinit var buttonStart: Button
    private lateinit var tilt: TiltManager

    private val viewModel: GameViewModel by viewModel()

    private var running = false
    private var paused = false
    private var aliveInsects = 0
    private var remainingMillis = 0L
    private var goldRate = 7500.0

    private var speed = 5
    private var maxInsects = 10
    private var bonusIntervalSec = 15
    private var roundSec = 120

    private lateinit var challenge: DailyChallenge
    private val trackers = mutableMapOf<String, ChallengeTracker>()
    private val doneFlags = mutableMapOf<String, Boolean>()
    private var historyCount = 0
    private var historyStreak = 0
    private var shieldUsed = false

    private val handler = Handler(Looper.getMainLooper())
    private var spawnRunnable: Runnable? = null
    private var tickerRunnable: Runnable? = null
    private var physicsRunnable: Runnable? = null
    private var scoreLadybugRunnable: Runnable? = null
    private var tiltLadybugRunnable: Runnable? = null

    private var physicsActive = false
    private var physicsUntil = 0L
    private val bugs = mutableListOf<Bug>()

    private class Bug(val view: ImageView, val type: InsectType) {
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var amplitude = 0f
        var wavePhase = 0f
        val size get() = view.width.toFloat().coerceAtLeast(1f)
    }

    private val difficulty get() = Session.currentPlayer?.difficulty ?: 1
    private val d get() = (difficulty - 1) / 9f
    private val rewardMult get() = 1f + d * 0.8f
    private val sizeMult get() = 1.2f - d * 0.5f
    private val penaltyMult get() = 1f + d * 1f
    private val poisonChance get() = if (difficulty >= 4) d * 0.35f else 0f

    private val currentPlayerName get() = Session.currentPlayer?.fullName ?: "Гость"
    private val tracker get() = trackers.getOrPut(currentPlayerName) { ChallengeTracker(challenge) }
    private val challengeDone get() = doneFlags[currentPlayerName] == true
    private val boosted get() = challengeDone
    private val ruleFast get() = ::challenge.isInitialized && challenge.ruleId == DailyChallenge.RULE_FAST_POINTS
    private val speedMult get() = (0.8f + d * 0.6f) * if (ruleFast) 1.2f else 1f
    private val pointsMult get() = if (ruleFast) 1.2f else 1f
    private val ladyRain get() = ::challenge.isInitialized && challenge.ruleId == DailyChallenge.RULE_LADY_RAIN

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        field = view.findViewById(R.id.gameField)
        textScore = view.findViewById(R.id.textScore)
        textTimer = view.findViewById(R.id.textTimer)
        textChallenge = view.findViewById(R.id.textChallenge)
        buttonStart = view.findViewById(R.id.buttonStart)
        tilt = TiltManager(requireContext())

        val cal = Calendar.getInstance()
        challenge = DailyChallenge.forDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )

        buttonStart.setOnClickListener { startRound() }

        view.findViewById<Button>(R.id.buttonToSettings).setOnClickListener {
            (requireActivity() as MainActivity).openTab(3)
        }
        view.findViewById<Button>(R.id.buttonToAuthors).setOnClickListener {
            (requireActivity() as MainActivity).openTab(2)
        }
        view.findViewById<Button>(R.id.buttonToRules).setOnClickListener {
            (requireActivity() as MainActivity).openTab(1)
        }
        updateChallengeText()
        showScore()
    }

    override fun onResume() {
        super.onResume()
        tilt.register()
        viewLifecycleOwner.lifecycleScope.launch {
            val dao = AppDatabase.get(requireContext()).dao()
            val name = currentPlayerName
            if (!doneFlags.containsKey(name)) {
                doneFlags[name] = dao.challengeByDate(challenge.dateKey, name) != null
            }
            reloadHistory(dao, name)
            updateChallengeText()
        }
        resumeGame()
    }

    override fun onPause() {
        pauseGame()
        tilt.unregister()
        BugSound.stop()
        super.onPause()
    }

    private suspend fun reloadHistory(dao: AppDao, name: String) {
        historyCount = dao.challengesDone(name)
        val days = dao.challengeCompletedAt(name).map { it / 86_400_000L }.toSet()
        historyStreak = DailyChallenge.streakDays(days, System.currentTimeMillis() / 86_400_000L)
    }

    private fun updateChallengeText() {
        if (!::challenge.isInitialized) return
        textChallenge.text = buildString {
            append("Испытание дня ($currentPlayerName): ${challenge.targetType.name} ×${challenge.targetCount} ")
            append("(${tracker.progress}/${challenge.targetCount})\n")
            append("Правило: ${challenge.ruleText}\n")
            append(if (challengeDone) "Выполнено! Награда активна: усиленное комбо" else challenge.rewardText)
            append("\nИстория: $historyCount дн., серия $historyStreak")
        }
    }

    private fun pauseGame() {
        if (!running || paused) return
        paused = true
        stopAllSchedulers()
        textTimer.text = "Пауза"
    }

    private fun resumeGame() {
        if (!running || !paused) return
        paused = false
        scheduleTick()
        scheduleSpawn(500L)
        scheduleBonuses()
        startPhysicsLoop()
    }

    private fun loadSettings() {
        val prefs = requireContext().getSharedPreferences(SettingsFragment.PREFS_NAME, Context.MODE_PRIVATE)
        speed = prefs.getInt(SettingsFragment.KEY_SPEED, 5)
        maxInsects = prefs.getInt(SettingsFragment.KEY_ROACHES, 10)
        bonusIntervalSec = prefs.getInt(SettingsFragment.KEY_BONUS, 15)
        roundSec = prefs.getInt(SettingsFragment.KEY_ROUND, 120)
    }

    private fun startRound() {
        if (running) return
        loadSettings()
        running = true
        paused = false
        physicsActive = false
        shieldUsed = false
        viewModel.score = 0
        viewModel.combo = 0
        viewModel.isRoundActive = true
        aliveInsects = 0
        bugs.clear()
        showScore()
        field.removeAllViews()
        buttonStart.isEnabled = false
        buttonStart.text = "Раунд идёт…"
        remainingMillis = roundSec * 1000L
        showTimer()

        viewModel.loadGoldRate()
        goldRate = viewModel.goldRate

        scheduleTick()
        scheduleSpawn(500L)
        scheduleBonuses()
        startPhysicsLoop()
    }

    private fun scheduleTick() {
        cancelTicker()
        val r = object : Runnable {
            override fun run() {
                if (!running || paused) return
                remainingMillis -= (1000f * speed / 5f).toLong()
                if (remainingMillis <= 0) {
                    remainingMillis = 0
                    showTimer()
                    endRound()
                    return
                }
                showTimer()
                handler.postDelayed(this, 1000)
            }
        }
        tickerRunnable = r
        handler.postDelayed(r, 1000)
    }

    private fun cancelTicker() {
        tickerRunnable?.let { handler.removeCallbacks(it) }
        tickerRunnable = null
    }

    private fun showTimer() {
        textTimer.text = "Осталось: ${(remainingMillis + 999) / 1000} сек"
    }

    private fun scheduleSpawn(delay: Long) {
        cancelSpawner()
        val r = object : Runnable {
            override fun run() {
                if (!running || paused) return
                if (aliveInsects < maxInsects) spawnInsect(pickCommon())
                handler.postDelayed(this, Random.nextLong(250, 900))
            }
        }
        spawnRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun cancelSpawner() {
        spawnRunnable?.let { handler.removeCallbacks(it) }
        spawnRunnable = null
    }

    private fun pickCommon(): InsectType =
        if (Random.nextFloat() < poisonChance) InsectType.TOXIC else InsectType.COMMON.random()

    private fun scheduleBonuses() {
        cancelBonusSchedulers()
        val scoreInterval = if (ladyRain) 10_000L else 20_000L
        val tiltInterval = if (ladyRain) bonusIntervalSec * 500L else bonusIntervalSec * 1000L

        val rScore = object : Runnable {
            override fun run() {
                if (!running || paused) return
                spawnInsect(InsectType.LADYBUG_SCORE)
                handler.postDelayed(this, scoreInterval)
            }
        }
        scoreLadybugRunnable = rScore
        handler.postDelayed(rScore, scoreInterval / 2)

        val rTilt = object : Runnable {
            override fun run() {
                if (!running || paused) return
                if (!physicsActive) spawnInsect(InsectType.TILT_BONUS)
                handler.postDelayed(this, tiltInterval)
            }
        }
        tiltLadybugRunnable = rTilt
        handler.postDelayed(rTilt, tiltInterval)
    }

    private fun cancelBonusSchedulers() {
        scoreLadybugRunnable?.let { handler.removeCallbacks(it) }
        tiltLadybugRunnable?.let { handler.removeCallbacks(it) }
        scoreLadybugRunnable = null
        tiltLadybugRunnable = null
    }

    private fun stopAllSchedulers() {
        cancelTicker()
        cancelSpawner()
        cancelBonusSchedulers()
        stopPhysicsLoop()
    }

    private fun startPhysicsLoop() {
        if (physicsRunnable != null) return
        val r = object : Runnable {
            override fun run() {
                if (!running || paused) return
                stepBugs()
                handler.postDelayed(this, 16)
            }
        }
        physicsRunnable = r
        handler.postDelayed(r, 16)
    }

    private fun stopPhysicsLoop() {
        physicsRunnable?.let { handler.removeCallbacks(it) }
        physicsRunnable = null
    }

    private fun stepBugs() {
        val w = field.width.toFloat()
        val h = field.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val dt = 16f
        val gravityPx = 0.004f
        val now = System.currentTimeMillis()

        if (physicsActive && now >= physicsUntil) {
            physicsActive = false
            BugSound.stop()
            if (running && !paused) showTimer()
        }

        val iter = bugs.iterator()
        while (iter.hasNext()) {
            val b = iter.next()

            if (physicsActive) {
                b.vx += tilt.tiltX * gravityPx * dt
                b.vy += tilt.tiltY * gravityPx * dt
                b.x += b.vx * dt
                b.y += b.vy * dt
                if (b.x < 0f) { b.x = 0f; b.vx = abs(b.vx) * 0.85f }
                if (b.y < 0f) { b.y = 0f; b.vy = abs(b.vy) * 0.85f }
                if (b.x + b.size > w) { b.x = w - b.size; b.vx = -abs(b.vx) * 0.85f }
                if (b.y + b.size > h) { b.y = h - b.size; b.vy = -abs(b.vy) * 0.85f }
                b.view.translationX = b.x
                b.view.translationY = b.y
            } else {
                b.wavePhase += hypot(b.vx, b.vy) * dt / 30f
                b.x += b.vx * dt
                b.y += b.vy * dt
                if (b.type.zigzag) {
                    val perpX = -b.vy
                    val perpY = b.vx
                    b.view.translationX = b.x + perpX * sin(b.wavePhase.toDouble()).toFloat() * b.amplitude
                    b.view.translationY = b.y + perpY * sin(b.wavePhase.toDouble()).toFloat() * b.amplitude
                } else {
                    b.view.translationX = b.x
                    b.view.translationY = b.y
                }
                if (b.x < -b.size || b.x > w || b.y < -b.size || b.y > h) {
                    val harmless = b.type.toxic || b.type.tiltBonus || b.type === InsectType.LADYBUG_SCORE
                    if (!harmless) miss(b.type, b.view)
                    field.removeView(b.view)
                    iter.remove()
                    aliveInsects--
                }
            }
        }
    }

    private fun spawnInsect(type: InsectType) {
        val size = dp((type.sizeDp * sizeMult).roundToInt())
        val insectView = ImageView(requireContext()).apply {
            setImageResource(drawableRes(type.image))
            when {
                type.toxic -> setColorFilter(toxicFilter())
                type.tiltBonus -> setColorFilter(goldenFilter())
            }
            layoutParams = FrameLayout.LayoutParams(size, size)
        }
        field.addView(insectView)
        aliveInsects++

        val fieldW = field.width.toFloat()
        val fieldH = field.height.toFloat()
        if (fieldW <= 0f || fieldH <= 0f) {
            field.removeView(insectView)
            aliveInsects--
            return
        }

        val bug = Bug(insectView, type)
        bug.x = Random.nextFloat() * maxOf(fieldW - size, 1f)
        bug.y = Random.nextFloat() * maxOf(fieldH - size, 1f)

        val edge = Random.nextInt(4)
        val targetX = when (edge) {
            0 -> Random.nextFloat() * fieldW
            1 -> Random.nextFloat() * fieldW
            2 -> 0f
            else -> fieldW
        }
        val targetY = when (edge) {
            0 -> 0f
            1 -> fieldH
            2 -> Random.nextFloat() * fieldH
            else -> Random.nextFloat() * fieldH
        }

        val dx = targetX - bug.x
        val dy = targetY - bug.y
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val v = type.baseSpeed * (speed / 5f) * speedMult * Random.nextFloat().coerceAtLeast(0.7f)
        bug.vx = dx / dist * v
        bug.vy = dy / dist * v

        if (type.zigzag) {
            bug.amplitude = size * 1.2f
            bug.wavePhase = Random.nextFloat() * Math.PI.toFloat()
        }

        insectView.setOnClickListener {
            if (paused) return@setOnClickListener
            kill(type, insectView)
            bugs.removeAll { it.view === insectView }
            field.removeView(insectView)
            aliveInsects--
        }
        bugs.add(bug)
    }

    private fun kill(type: InsectType, view: View) {
        when {
            type.tiltBonus -> activateTiltMode()
            type === InsectType.LADYBUG_SCORE -> {
                val pts = goldPoints()
                viewModel.combo++
                viewModel.score += pts
                showScore()
                floatText("+$pts", view, 0xFFFF6B00.toInt())
            }
            type.toxic -> {
                if (challenge.ruleId == DailyChallenge.RULE_POISON_SAFE) {
                    viewModel.score += 5
                    showScore()
                    floatText("+5", view, 0xFF388E3C.toInt())
                } else {
                    viewModel.combo = 0
                    viewModel.score += type.points
                    showScore()
                    floatText(type.points.toString(), view, 0xFFD32F2F.toInt())
                }
            }
            else -> {
                val pts = earnedPoints(type)
                viewModel.combo++
                viewModel.score += pts
                showScore()
                floatText("+$pts", view, 0xFF388E3C.toInt())
                registerChallengeKill(type, view)
            }
        }
    }

    private fun registerChallengeKill(type: InsectType, view: View) {
        val t = tracker
        t.registerKill(type)
        if (t.isCompleted && !challengeDone) {
            val name = currentPlayerName
            doneFlags[name] = true
            floatText("Испытание выполнено!", view, 0xFFFFD700.toInt())
            viewLifecycleOwner.lifecycleScope.launch {
                val dao = AppDatabase.get(requireContext()).dao()
                dao.insertChallenge(
                    ChallengeRecord(
                        challenge.dateKey,
                        name,
                        System.currentTimeMillis(),
                        challenge.targetType.name,
                        challenge.targetCount,
                        challenge.ruleId
                    )
                )
                reloadHistory(dao, name)
                updateChallengeText()
            }
        }
        updateChallengeText()
    }

    private fun miss(type: InsectType, view: View) {
        if (type.toxic || type.tiltBonus || type === InsectType.LADYBUG_SCORE) return
        val shield = challenge.ruleId == DailyChallenge.RULE_COMBO_SHIELD && !shieldUsed
        if (shield) shieldUsed = true else viewModel.combo = 0
        val pen = (type.penalty * penaltyMult).roundToInt()
        if (pen == 0) return
        viewModel.score -= pen
        showScore()
        floatText("−$pen", view, 0xFFD32F2F.toInt())
    }

    private fun earnedPoints(type: InsectType): Int =
        kotlin.math.round(
            type.points * rewardMult * pointsMult * Scoring.comboMult(viewModel.combo, boosted)
        ).toInt()

    private fun goldPoints(): Int {
        val base = (goldRate / 100.0).toInt().coerceAtLeast(1)
        return kotlin.math.round(
            base * rewardMult * pointsMult * Scoring.comboMult(viewModel.combo, boosted)
        ).toInt()
    }

    private fun activateTiltMode() {
        physicsActive = true
        physicsUntil = System.currentTimeMillis() + 15_000L
        textTimer.text = "Наклон активен! 15 сек"
        BugSound.startScream(requireContext())
    }

    private fun endRound() {
        running = false
        paused = false
        physicsActive = false
        viewModel.isRoundActive = false
        stopAllSchedulers()
        BugSound.stop()
        bugs.clear()
        field.removeAllViews()
        aliveInsects = 0
        buttonStart.isEnabled = true
        buttonStart.text = "Ещё раз"
        textTimer.text = "Раунд окончен"

        val player = Session.currentPlayer
        viewLifecycleOwner.lifecycleScope.launch {
            val dao = AppDatabase.get(requireContext()).dao()
            saveOrImprove(
                dao,
                RecordEntity(
                    playerName = player?.fullName ?: "Гость",
                    score = viewModel.score,
                    difficulty = player?.difficulty ?: 1,
                    dateMillis = System.currentTimeMillis()
                )
            )
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Раунд окончен")
            .setMessage("Твой результат: ${viewModel.score} очков")
            .setPositiveButton("Ещё раз") { _, _ -> startRound() }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    override fun onDestroyView() {
        running = false
        stopAllSchedulers()
        BugSound.stop()
        bugs.clear()
        super.onDestroyView()
    }

    private fun showScore() {
        textScore.text = if (viewModel.combo > 1)
            "Очки: ${viewModel.score} | комбо: ${viewModel.combo}"
        else
            "Очки: ${viewModel.score}"
    }

    private fun floatText(text: String, at: View, color: Int) {
        val maxX = (field.width - dp(40)).toFloat().coerceAtLeast(0f)
        val maxY = (field.height - dp(40)).toFloat().coerceAtLeast(0f)
        val px = at.translationX.coerceIn(0f, maxX)
        val py = at.translationY.coerceIn(0f, maxY)
        val label = TextView(requireContext()).apply {
            this.text = text
            setTextColor(color)
            textSize = 18f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        field.addView(label)
        label.translationX = px
        label.translationY = py
        label.animate().alpha(0f).translationY(py - dp(40))
            .setDuration(600).withEndAction { field.removeView(label) }
    }

    private fun goldenFilter(): ColorMatrixColorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
        setSaturation(0f)
        postConcat(ColorMatrix(floatArrayOf(
            1.2f, 0f, 0f, 0f, 40f,
            0f, 1.0f, 0f, 0f, 20f,
            0f, 0f, 0.2f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )))
    })

    private fun toxicFilter(): ColorMatrixColorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
        postConcat(ColorMatrix(floatArrayOf(
            0.9f, 0f, 0f, 0f, 30f,
            0f, 0.3f, 0f, 0f, 0f,
            0f, 0f, 1.1f, 0f, 30f,
            0f, 0f, 0f, 1f, 0f
        )))
    })

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun drawableRes(name: String): Int {
        val res = resources.getIdentifier(name, "drawable", requireContext().packageName)
        return if (res != 0) res else R.mipmap.ic_launcher
    }
}