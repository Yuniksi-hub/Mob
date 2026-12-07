package com.mosman.zhuki

import kotlin.random.Random

data class DailyChallenge(
    val dateKey: Int,
    val targetType: InsectType,
    val targetCount: Int,
    val ruleId: Int,
    val ruleText: String,
    val rewardText: String
) {
    companion object {
        const val RULE_COMBO_SHIELD = 0
        const val RULE_POISON_SAFE = 1
        const val RULE_FAST_POINTS = 2
        const val RULE_LADY_RAIN = 3

        fun dateKey(year: Int, month: Int, day: Int) = year * 10000 + month * 100 + day

        fun forDate(year: Int, month: Int, day: Int): DailyChallenge {
            val key = dateKey(year, month, day)
            val rnd = Random(key)
            val targetType = InsectType.COMMON[rnd.nextInt(InsectType.COMMON.size)]
            val targetCount = rnd.nextInt(5, 16)
            val ruleId = rnd.nextInt(4)
            val ruleText = when (ruleId) {
                RULE_COMBO_SHIELD -> "Щит комбо: первый промах за раунд не сбрасывает комбо"
                RULE_POISON_SAFE -> "Яд безопасен: тап по ядовитому жуку даёт +5 вместо −40"
                RULE_FAST_POINTS -> "Кураж: насекомые на 20% быстрее, очки ×1.2"
                else -> "Дождь коровок: бонусы появляются вдвое чаще"
            }
            return DailyChallenge(
                key, targetType, targetCount, ruleId, ruleText,
                "Награда: усиленное комбо (+15% за попадание вместо +10%) до конца дня"
            )
        }

        fun streakDays(completedDayNumbers: Set<Long>, todayDayNumber: Long): Int {
            var s = 0
            var d = todayDayNumber
            if (!completedDayNumbers.contains(d)) d -= 1
            while (completedDayNumbers.contains(d)) {
                s++
                d -= 1
            }
            return s
        }
    }
}

class ChallengeTracker(val challenge: DailyChallenge) {
    var progress = 0
        private set
    val isCompleted get() = progress >= challenge.targetCount
    fun registerKill(type: InsectType) {
        if (isCompleted) return
        if (type === challenge.targetType) progress++
    }
}

object Scoring {
    fun comboStep(boosted: Boolean) = if (boosted) 0.15f else 0.10f
    fun comboMult(combo: Int, boosted: Boolean) = 1f + minOf(combo, 10) * comboStep(boosted)
}