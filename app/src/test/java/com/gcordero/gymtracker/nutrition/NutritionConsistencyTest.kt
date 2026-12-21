package com.gcordero.gymtracker.nutrition

import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.ui.screens.nutrition.NutritionConsistency
import com.gcordero.gymtracker.ui.screens.nutrition.RewardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class NutritionConsistencyTest {

    private val today: Calendar = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 6, 12, 0, 0) }
    private val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)

    private fun key(daysAgo: Int): String {
        val c = today.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return fmt.format(c.time)
    }

    private fun log(daysAgo: Int, meal: MealType = MealType.SNACK, protein: Double = 0.0) =
        NutritionLog(dateKey = key(daysAgo), mealType = meal.name, proteinG = protein)

    @Test
    fun streakCountsThroughTodayWhenLogged() {
        val c = NutritionConsistency.compute(listOf(log(0), log(1), log(2), log(4)), today)
        assertEquals(3, c.streak)
        assertTrue(c.loggedToday)
    }

    @Test
    fun streakStaysAliveThroughYesterdayWhenTodayIsEmpty() {
        val c = NutritionConsistency.compute(listOf(log(1), log(2)), today)
        assertEquals(2, c.streak)
        assertFalse(c.loggedToday)
    }

    @Test
    fun streakBreaksAfterAMissedDay() {
        val c = NutritionConsistency.compute(listOf(log(2), log(3), log(4), log(5)), today)
        assertEquals(0, c.streak)
        assertEquals(4, c.bestStreak)
    }

    @Test
    fun weekCountsMainMealsOnly() {
        val c = NutritionConsistency.compute(
            listOf(log(0, MealType.BREAKFAST), log(0, MealType.SNACK), log(0, MealType.LUNCH), log(0, MealType.LUNCH)),
            today
        )
        assertEquals(7, c.week.size)
        assertEquals(2, c.week.last().mainMeals)
        assertTrue(c.week.last().isToday)
    }

    @Test
    fun firstLogOfDayHittingMilestoneWinsOverEverything() {
        // Ayer y anteayer registrados → hoy es el día 3 = hito.
        val before = NutritionConsistency.compute(listOf(log(1), log(2)), today)
        val r = NutritionConsistency.rewardFor(before, emptyList(), log(0, MealType.BREAKFAST, 200.0), proteinTarget = 150)
        assertEquals(RewardKind.STREAK_MILESTONE, r.kind)
        assertEquals(3, r.value)
        assertTrue(r.isBig)
    }

    @Test
    fun thirdMainMealCompletesTheDay() {
        val todayLogs = listOf(log(0, MealType.BREAKFAST), log(0, MealType.LUNCH))
        val before = NutritionConsistency.compute(todayLogs, today)
        val r = NutritionConsistency.rewardFor(before, todayLogs, log(0, MealType.DINNER), proteinTarget = 150)
        assertEquals(RewardKind.DAY_COMPLETE, r.kind)
    }

    @Test
    fun crossingProteinTargetIsRewardedOnce() {
        val todayLogs = listOf(log(0, MealType.BREAKFAST, 100.0))
        val before = NutritionConsistency.compute(todayLogs, today)
        val crossing = NutritionConsistency.rewardFor(before, todayLogs, log(0, MealType.SNACK, 60.0), proteinTarget = 150)
        assertEquals(RewardKind.PROTEIN_GOAL, crossing.kind)

        val already = todayLogs + log(0, MealType.SNACK, 60.0)
        val after = NutritionConsistency.rewardFor(before, already, log(0, MealType.SNACK, 10.0), proteinTarget = 150)
        assertEquals(RewardKind.MEAL_LOGGED, after.kind)
    }

    @Test
    fun firstEverLogStartsTheStreak() {
        val before = NutritionConsistency.compute(emptyList(), today)
        val r = NutritionConsistency.rewardFor(before, emptyList(), log(0), proteinTarget = 150)
        assertEquals(RewardKind.STREAK_STARTED, r.kind)
        assertFalse(r.isBig)
    }

    @Test
    fun dinnerTitleAgreesInGender() {
        val todayLogs = listOf(log(0, MealType.SNACK))
        val before = NutritionConsistency.compute(todayLogs, today)
        val r = NutritionConsistency.rewardFor(before, todayLogs, log(0, MealType.DINNER), proteinTarget = 0)
        assertEquals("Cena anotada", r.title)
    }
}
