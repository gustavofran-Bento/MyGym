package com.gustavobento.mygym.util

import com.gustavobento.mygym.model.DayResult
import com.gustavobento.mygym.model.Macros
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayEvaluatorTest {

    private val goals = Macros(calories = 3000.0, protein = 150.0, carbs = 400.0, fat = 80.0)

    private fun evaluate(calories: Double, protein: Double, glasses: Int, workoutScheduled: Boolean = true, workoutDone: Boolean = true) =
        DayEvaluator.evaluate(
            consumed = Macros(calories, protein, 0.0, 0.0),
            goals = goals,
            waterGlasses = glasses,
            waterGoal = 8,
            workoutScheduled = workoutScheduled,
            workoutDone = workoutDone,
        )

    @Test
    fun `bateu todas as metas`() {
        val day = evaluate(calories = 2950.0, protein = 150.0, glasses = 8)
        assertEquals(DayResult.ALL_GOALS_MET, day.result)
        assertEquals(4, day.metCount)
    }

    @Test
    fun `faltou so um pouco`() {
        // 80% das calorias, 80% da proteína, 6 copos e treino feito
        val day = evaluate(calories = 2400.0, protein = 120.0, glasses = 6)
        assertEquals(DayResult.ALMOST_THERE, day.result)
        assertEquals(1, day.metCount)
    }

    @Test
    fun `falta bastante`() {
        val day = evaluate(calories = 900.0, protein = 40.0, glasses = 2)
        assertEquals(DayResult.FAR_FROM_GOALS, day.result)
    }

    @Test
    fun `comer demais nao bate a meta de calorias`() {
        val day = evaluate(calories = 3700.0, protein = 160.0, glasses = 8) // 123% das calorias
        val caloriesCheck = day.checks.first { it.label == "Calorias" }
        assertFalse(caloriesCheck.isMet)
        assertFalse(caloriesCheck.isNear)
        assertEquals(DayResult.FAR_FROM_GOALS, day.result)
    }

    @Test
    fun `dia de descanso conta como meta de treino cumprida`() {
        val day = evaluate(calories = 3000.0, protein = 150.0, glasses = 8, workoutScheduled = false, workoutDone = false)
        assertTrue(day.checks.first { it.label == "Treino" }.isMet)
        assertEquals(DayResult.ALL_GOALS_MET, day.result)
    }

    @Test
    fun `treino marcado e nao feito impede o quase`() {
        val day = evaluate(calories = 3000.0, protein = 150.0, glasses = 8, workoutScheduled = true, workoutDone = false)
        assertEquals(DayResult.FAR_FROM_GOALS, day.result)
        assertEquals(3, day.metCount)
    }
}
