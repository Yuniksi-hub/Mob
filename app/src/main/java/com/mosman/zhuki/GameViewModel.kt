package com.mosman.zhuki

import androidx.lifecycle.ViewModel
import com.mosman.zhuki.data.GoldRateRepository

class GameViewModel(private val repo: GoldRateRepository) : ViewModel() {
    var score = 0
    var combo = 0
    var isRoundActive = false
    var goldRate = GoldRateRepository.DEFAULT_RATE

    fun loadGoldRate() {
        goldRate = repo.currentRate()
    }
}