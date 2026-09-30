package com.mosman.zhuki

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.fragment.app.Fragment

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    companion object {
        const val PREFS_NAME = "game_settings"
        const val KEY_SPEED = "speed"
        const val KEY_ROACHES = "max_roaches"
        const val KEY_BONUS = "bonus_interval"
        const val KEY_ROUND = "round_duration"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bind(view, R.id.seekSpeed, R.id.labelSpeed, 1, 1, "Скорость игры: %d", KEY_SPEED, 5)
        bind(view, R.id.seekRoaches, R.id.labelRoaches, 1, 1, "Макс. тараканов на экране: %d", KEY_ROACHES, 10)
        bind(view, R.id.seekBonus, R.id.labelBonus, 5, 1, "Интервал появления бонусов: %d сек", KEY_BONUS, 15)
        bind(view, R.id.seekRound, R.id.labelRound, 3, 10, "Длительность раунда: %d сек", KEY_ROUND, 120)
    }

    private fun bind(
        view: View, seekId: Int, labelId: Int,
        offset: Int, mult: Int, template: String,
        key: String, defaultValue: Int
    ) {
        val seek = view.findViewById<SeekBar>(seekId)
        val label = view.findViewById<TextView>(labelId)
        val prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val saved = prefs.getInt(key, defaultValue)
        seek.progress = saved / mult - offset

        val show = { progress: Int ->
            label.text = template.replace("%d", ((progress + offset) * mult).toString())
        }

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                show(progress)
                if (fromUser) {
                    prefs.edit().putInt(key, (progress + offset) * mult).apply()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        show(seek.progress)
    }
}