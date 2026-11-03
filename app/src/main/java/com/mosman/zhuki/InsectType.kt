package com.mosman.zhuki

data class InsectType(
    val name: String,
    val image: String,
    val points: Int,
    val penalty: Int,
    val baseSpeed: Float,
    val sizeDp: Int,
    val zigzag: Boolean,
    val toxic: Boolean = false
) {
    companion object {
        val BEETLE = InsectType("Жук", "beetle", 10, 5, 0.16f, 80, false)
        val COCKROACH = InsectType("Таракан", "cockroach", 20, 8, 0.28f, 72, false)
        val FLY = InsectType("Муха", "fly", 30, 10, 0.40f, 64, true)
        val LADYBUG_SCORE = InsectType("Божья коровка", "ladybug", 50, 0, 0.36f, 68, true)
        val TILT_BONUS = InsectType("Золотая божья коровка", "gold_ladybug", 100, 0, 0.36f, 40, true)
        val TOXIC = InsectType("Ядовитый жук", "beetle", -40, 0, 0.44f, 72, true, toxic = true)
        val COMMON = listOf(BEETLE, COCKROACH, FLY)
    }
}