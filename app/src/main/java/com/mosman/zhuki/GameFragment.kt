package com.mosman.zhuki

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import kotlin.math.sin
import kotlin.random.Random

class GameFragment : Fragment(R.layout.fragment_game) {

    private lateinit var field: FrameLayout
    private lateinit var textScore: TextView
    private lateinit var textTimer: TextView
    private lateinit var buttonStart: Button

    private var score = 0
    private var running = false
    private var aliveInsects = 0

    private var speed = 5
    private var maxInsects = 10
    private var bonusIntervalSec = 15
    private var roundSec = 120

    private val handler = Handler(Looper.getMainLooper())
    private var spawnRunnable: Runnable? = null
    private var bonusRunnable: Runnable? = null
    private var countDown: CountDownTimer? = null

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
        score = 0
        aliveInsects = 0
        showScore()
        textTimer.text = "Осталось: $roundSec сек"
        field.removeAllViews()
        buttonStart.isEnabled = false
        buttonStart.text = "Раунд идёт…"

        countDown = object : CountDownTimer(roundSec * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                textTimer.text = "Осталось: ${millisUntilFinished / 1000} сек"
            }
            override fun onFinish() = endRound()
        }.start()

        scheduleSpawn(500L)
        scheduleBonus(bonusIntervalSec * 1000L)
    }

    private fun scheduleSpawn(delay: Long) {
        val r = object : Runnable {
            override fun run() {
                if (!running) return
                if (aliveInsects < maxInsects) spawnInsect(InsectType.COMMON.random())
                handler.postDelayed(this, Random.nextLong(250, 900))
            }
        }
        spawnRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun scheduleBonus(delay: Long) {
        val r = object : Runnable {
            override fun run() {
                if (!running) return
                spawnInsect(InsectType.BONUS)
                handler.postDelayed(this, bonusIntervalSec * 1000L)
            }
        }
        bonusRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun spawnInsect(type: InsectType) {
        val size = dp(type.sizeDp)
        val insectView = ImageView(requireContext()).apply {
            setImageResource(drawableRes(type.image))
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
        val amplitude = size * 1.2f

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = type.baseDurationMs * 5 / speed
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
                    aliveInsects--
                    if (insectView.tag == null) miss(type, insectView)
                    field.removeView(insectView)
                }
            })
        }

        insectView.setOnClickListener {
            if (insectView.tag != null) return@setOnClickListener
            insectView.tag = "killed"
            animator.cancel()
            kill(type, insectView)
        }

        animator.start()
    }

    private fun kill(type: InsectType, view: View) {
        score += type.points
        showScore()
        floatText("+${type.points}", view, 0xFF388E3C.toInt())
        field.removeView(view)
    }

    private fun miss(type: InsectType, view: View) {
        if (type.penalty == 0) return
        score -= type.penalty
        showScore()

        val maxX = (field.width - dp(40)).toFloat().coerceAtLeast(0f)
        val maxY = (field.height - dp(40)).toFloat().coerceAtLeast(0f)
        val px = view.translationX.coerceIn(0f, maxX)
        val py = view.translationY.coerceIn(0f, maxY)

        val label = TextView(requireContext()).apply {
            text = "−${type.penalty}"
            setTextColor(0xFFD32F2F.toInt())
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

    private fun floatText(text: String, at: View, color: Int) {
        val label = TextView(requireContext()).apply {
            this.text = text
            this.setTextColor(color)
            textSize = 18f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        field.addView(label)
        label.translationX = at.translationX
        label.translationY = at.translationY
        label.animate().alpha(0f).translationY(label.translationY - dp(40))
            .setDuration(600).withEndAction { field.removeView(label) }
    }

    private fun endRound() {
        running = false
        spawnRunnable?.let { handler.removeCallbacks(it) }
        bonusRunnable?.let { handler.removeCallbacks(it) }
        countDown?.cancel()
        field.removeAllViews()
        aliveInsects = 0
        buttonStart.isEnabled = true
        buttonStart.text = "Ещё раз"
        textTimer.text = "Раунд окончен"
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
        countDown?.cancel()
        super.onDestroyView()
    }

    private fun showScore() {
        textScore.text = "Очки: $score"
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun drawableRes(name: String): Int {
        val res = resources.getIdentifier(name, "drawable", requireContext().packageName)
        return if (res != 0) res else R.mipmap.ic_launcher
    }
}