package com.mosman.zhuki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyChallengeTest {

    @Test
    fun challengeDeterministicForSameDate() {
        val a = DailyChallenge.forDate(2026, 12, 6)
        val b = DailyChallenge.forDate(2026, 12, 6)
        assertEquals(a, b)
    }

    @Test
    fun challengeParamsWithinBounds() {
        val c = DailyChallenge.forDate(2026, 12, 6)
        assertTrue(c.targetCount in 5..15)
        assertTrue(c.ruleId in 0..3)
        assertTrue(c.targetType in InsectType.COMMON)
    }

    @Test
    fun trackerCountsOnlyTargetTypeAndCompletes() {
        val ch = DailyChallenge.forDate(2026, 12, 6)
        val t = ChallengeTracker(ch)
        val other = InsectType.COMMON.first { it !== ch.targetType }
        t.registerKill(other)
        t.registerKill(other)
        assertEquals(0, t.progress)
        repeat(ch.targetCount) { t.registerKill(ch.targetType) }
        assertTrue(t.isCompleted)
        t.registerKill(ch.targetType)
        assertEquals(ch.targetCount, t.progress)
    }

    @Test
    fun comboBoostChangesMultiplier() {
        assertEquals(1.3f, Scoring.comboMult(3, false), 0.001f)
        assertEquals(1.45f, Scoring.comboMult(3, true), 0.001f)
    }

    @Test
    fun streakCountsConsecutiveDays() {
        val today = 20000L
        assertEquals(2, DailyChallenge.streakDays(setOf(today, today - 1, today - 3), today))
        assertEquals(0, DailyChallenge.streakDays(setOf(today - 5), today))
        assertEquals(3, DailyChallenge.streakDays(setOf(today - 1, today - 2, today - 3), today))
    }
}