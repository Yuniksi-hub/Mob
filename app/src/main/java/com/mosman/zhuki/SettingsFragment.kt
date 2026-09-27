package com.mosman.zhuki

import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.fragment.app.Fragment

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bind(view, R.id.seekSpeed, R.id.labelSpeed, 1, 1, "Скорость игры: %d")
        bind(view, R.id.seekRoaches, R.id.labelRoaches, 1, 1, "Макс. тараканов на экране: %d")
        bind(view, R.id.seekBonus, R.id.labelBonus, 5, 1, "Интервал появления бонусов: %d сек")
        bind(view, R.id.seekRound, R.id.labelRound, 3, 10, "Длительность раунда: %d сек")
    }

    private fun bind(view: View, seekId: Int, labelId: Int, offset: Int, mult: Int, template: String) {
        val seek = view.findViewById<SeekBar>(seekId)
        val label = view.findViewById<TextView>(labelId)
        val show = { progress: Int ->
            label.text = template.replace("%d", ((progress + offset) * mult).toString())
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) = show(progress)
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })
        show(seek.progress)
    }
}