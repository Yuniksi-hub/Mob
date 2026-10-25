package com.mosman.zhuki

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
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
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random
import kotlin.math.roundToInt

class GameFragment : Fragment(R.layout.fragment_game) {

    private lateinit var field: FrameLayout
    private lateinit var textScore: TextView
    private lateinit var textTimer: TextView
    private lateinit var buttonStart: Button

    private var score = 0
    private var running = false
    private var paused = false
    private var aliveInsects = 0
    private var combo = 0
    private var remainingMillis = 0L

    private var speed = 5
    private var maxInsects = 10
    private var bonusIntervalSec = 15
    private var roundSec = 120

    private val difficulty get() = Session.currentPlayer?.difficulty ?: 1
    private val d get() = (difficulty - 1) / 9f
    private val rewardMult get() = 1f + d * 0.8f
    private val speedMult get() = 0.8f + d * 0.6f
    private val sizeMult get() = 1.2f - d * 0.5f
    private val zigMult get() = 0.6f + d * 1.4f
    private val penaltyMult get() = 1f + d * 1f
    private val poisonChance get() = if (difficulty >= 4) d * 0.35f else 0f

    private val handler = Handler(Looper.getMainLooper())
    private var spawnRunnable: Runnable? = null
    private var bonusRunnable: Runnable? = null
    private var tickerRunnable: Runnable? = null
    private val animators = mutableSetOf<ValueAnimator>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        field = view.findViewById(R.id.gameField)
        textScore = view.findViewById(R.id.textScore)
        textTimer = view.findViewById(R.id.textTimer)
        buttonStart = view.findViewById(R.id.buttonStart)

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
    }

    // ---------- ПАУЗА / ВОЗОБНОВЛЕНИЕ ----------

    override fun onResume() {
        super.onResume()
        resumeGame()
    }

    override fun onPause() {
        pauseGame()
        super.onPause()
    }

    private fun pauseGame() {
        if (!running || paused) return
        paused = true
        spawnRunnable?.let { handler.removeCallbacks(it) }
        bonusRunnable?.let { handler.removeCallbacks(it) }
        tickerRunnable?.let { handler.removeCallbacks(it) }
        animators.forEach { it.pause() }
        textTimer.text = "Пауза"
    }

    private fun resumeGame() {
        if (!running || !paused) return
        paused = false
        scheduleTick()
        scheduleSpawn(500L)
        scheduleBonus(bonusIntervalSec * 1000L)
        animators.forEach { it.resume() }
    }

    // ---------- РАУНД ----------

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
        score = 0
        combo = 0
        aliveInsects = 0
        showScore()
        field.removeAllViews()
        buttonStart.isEnabled = false
        buttonStart.text = "Раунд идёт…"
        remainingMillis = roundSec * 1000L
        showTimer()
        scheduleTick()
        scheduleSpawn(500L)
        scheduleBonus(bonusIntervalSec * 1000L)
    }

    private fun scheduleTick() {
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

    private fun showTimer() {
        textTimer.text = "Осталось: ${(remainingMillis + 999) / 1000} сек"
    }

    private fun scheduleSpawn(delay: Long) {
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

    private fun pickCommon(): InsectType =
        if (Random.nextFloat() < poisonChance) InsectType.TOXIC else InsectType.COMMON.random()

    private fun scheduleBonus(delay: Long) {
        val r = object : Runnable {
            override fun run() {
                if (!running || paused) return
                spawnInsect(InsectType.BONUS)
                handler.postDelayed(this, bonusIntervalSec * 1000L)
            }
        }
        bonusRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun spawnInsect(type: InsectType) {
        val size = dp((type.sizeDp * sizeMult).roundToInt())
        val insectView = ImageView(requireContext()).apply {
            setImageResource(drawableRes(type.image))
            if (type.toxic) setColorFilter(0xCC9C27B0.toInt())
            layoutParams = FrameLayout.LayoutParams(size, size)
        }
        field.addView(insectView)
        aliveInsects++

        val fieldW = field.width.toFloat()
        val fieldH = field.height.toFloat()
        if (fieldW <= 0f || fieldH <= 0f) { field.removeView(insectView); aliveInsects--; return }

        val fromLeft = Random.nextBoolean()
        val startX = if (fromLeft) -size.toFloat() else fieldW
        val endX = if (fromLeft) fieldW else -size.toFloat()
        val baseY = Random.nextFloat() * maxOf(fieldH - size, 1f)
        val amplitude = size * zigMult

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = (type.baseDurationMs * 5 / speed / speedMult).toLong()
            addUpdateListener { a ->
                val t = a.animatedFraction
                insectView.translationX = startX + (endX - startX) * t
                insectView.translationY =
                    baseY + if (type.zigzag) (sin(t * Math.PI * 3) * amplitude).toFloat() else 0f
            }
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationStart(a: Animator) = Unit
                override fun onAnimationRepeat(a: Animator) = Unit
                override fun onAnimationCancel(a: Animator) = Unit
                override fun onAnimationEnd(a: Animator) {
                    animators.remove(a)
                    aliveInsects--
                    if (running && insectView.tag == null) miss(type, insectView)
                    field.removeView(insectView)
                }
            })
        }
        animators.add(animator)

        insectView.setOnClickListener {
            if (paused) return@setOnClickListener
            if (insectView.tag != null) return@setOnClickListener
            insectView.tag = "killed"
            animator.cancel()
            kill(type, insectView)
        }
        animator.start()
    }

    private fun kill(type: InsectType, view: View) {
        if (type.toxic) {
            combo = 0
            score += type.points
            showScore()
            floatText(type.points.toString(), view, 0xFFD32F2F.toInt())
            field.removeView(view)
            return
        }
        val pts = earnedPoints(type)
        combo++
        score += pts
        showScore()
        floatText("+$pts", view, 0xFF388E3C.toInt())
        field.removeView(view)
    }

    private fun miss(type: InsectType, view: View) {
        if (type.toxic) return
        combo = 0
        val pen = (type.penalty * penaltyMult).roundToInt()
        if (pen == 0) return
        score -= pen
        showScore()
        floatText("−$pen", view, 0xFFD32F2F.toInt())
    }

    private fun earnedPoints(type: InsectType): Int =
        round(type.points * rewardMult * (1f + minOf(combo, 10) * 0.1f)).toInt()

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

    private fun endRound() {
        running = false
        paused = false
        spawnRunnable?.let { handler.removeCallbacks(it) }
        bonusRunnable?.let { handler.removeCallbacks(it) }
        tickerRunnable?.let { handler.removeCallbacks(it) }
        animators.toList().forEach { it.cancel() }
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
                    score = score,
                    difficulty = player?.difficulty ?: 1,
                    dateMillis = System.currentTimeMillis()
                )
            )
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Раунд окончен")
            .setMessage("Твой результат: $score очков")
            .setPositiveButton("Ещё раз") { _, _ -> startRound() }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    override fun onDestroyView() {
        running = false
        spawnRunnable?.let { handler.removeCallbacks(it) }
        bonusRunnable?.let { handler.removeCallbacks(it) }
        tickerRunnable?.let { handler.removeCallbacks(it) }
        animators.toList().forEach { it.cancel() }
        animators.clear()
        super.onDestroyView()
    }

    private fun showScore() {
        textScore.text = if (combo > 1) "Очки: $score | комбо: $combo" else "Очки: $score"
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun drawableRes(name: String): Int {
        val res = resources.getIdentifier(name, "drawable", requireContext().packageName)
        return if (res != 0) res else R.mipmap.ic_launcher
    }
}