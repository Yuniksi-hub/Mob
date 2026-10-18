package com.mosman.zhuki

data class InsectType(
    val name: String,
    val image: String,
    val points: Int,
    val penalty: Int,
    val baseDurationMs: Long,
    val sizeDp: Int,
    val zigzag: Boolean,
    val toxic: Boolean = false
) {
    companion object {
        val BEETLE    = InsectType("Жук", "beetle", 10, 5, 3500, 80, false)
        val COCKROACH = InsectType("Таракан", "cockroach", 20, 8, 2400, 72, false)
        val FLY       = InsectType("Муха", "fly", 30, 10, 1700, 64, true)
        val BONUS     = InsectType("Божья коровка (бонус)", "ladybug", 50, 0, 1500, 68, true)
        val TOXIC     = InsectType("Ядовитый жук", "beetle", -40, 0, 2600, 72, true, toxic = true)
        val COMMON = listOf(BEETLE, COCKROACH, FLY)
    }
}