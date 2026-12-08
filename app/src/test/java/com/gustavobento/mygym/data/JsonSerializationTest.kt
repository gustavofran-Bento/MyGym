package com.gustavobento.mygym.data

import com.gustavobento.mygym.data.local.DayClosingJson
import com.gustavobento.mygym.data.local.DiaryEntryJson
import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.data.local.MacrosJson
import com.gustavobento.mygym.data.local.WorkoutJson
import com.gustavobento.mygym.data.local.WorkoutLogJson
import com.gustavobento.mygym.data.local.toJson
import com.gustavobento.mygym.data.local.toModel
import com.gustavobento.mygym.model.DayClosing
import com.gustavobento.mygym.model.DayResult
import com.gustavobento.mygym.model.DiaryEntry
import com.gustavobento.mygym.model.Exercise
import com.gustavobento.mygym.model.Macros
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.model.WorkoutLog
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Testes da conversão modelo ↔ JSON feita com kotlinx.serialization. */
class JsonSerializationTest {

    private val json = LocalStorage.json

    @Test
    fun `registro do diario vai e volta do JSON igual, com a data em texto`() {
        val entry = DiaryEntry(
            id = "1",
            date = LocalDate.of(2026, 12, 6),
            mealType = MealType.LUNCH,
            foodName = "Arroz branco cozido",
            grams = 150.0,
            macros = Macros(192.0, 3.75, 42.15, 0.3),
        )

        val text = json.encodeToString(DiaryEntryJson.serializer(), entry.toJson())

        assertTrue(text.contains("\"date\":\"2026-12-06\""))
        assertTrue(text.contains("\"mealType\":\"LUNCH\""))
        assertEquals(entry, json.decodeFromString(DiaryEntryJson.serializer(), text).toModel())
    }

    @Test
    fun `observacao nula do exercicio continua nula depois de salvar`() {
        val workouts = listOf(
            Workout(
                1, "A", "Peito", "Empurrar",
                listOf(
                    Exercise(1, "Supino", 4, 10, 30.0, notes = null),
                    Exercise(2, "Crucifixo", 3, 12, 12.0, notes = "Controle a descida"),
                ),
            ),
        )
        val serializer = ListSerializer(WorkoutJson.serializer())

        val text = json.encodeToString(serializer, workouts.map { it.toJson() })
        val restored = json.decodeFromString(serializer, text).map { it.toModel() }

        assertNull(restored[0].exercises[0].notes)
        assertEquals("Controle a descida", restored[0].exercises[1].notes)
        assertEquals(workouts, restored)
    }

    @Test
    fun `fechamento do dia guarda o horario e o resultado`() {
        val closing = DayClosing(
            date = LocalDate.of(2026, 12, 5),
            finishedAt = LocalTime.of(22, 30),
            consumed = Macros(3000.0, 150.0, 400.0, 80.0),
            goals = Macros(3070.0, 155.0, 420.0, 85.0),
            waterGlasses = 8,
            workoutDone = true,
            goalsMet = 4,
            totalGoals = 4,
            result = DayResult.ALL_GOALS_MET,
        )

        val text = json.encodeToString(DayClosingJson.serializer(), closing.toJson())

        assertTrue(text.contains("\"finishedAt\":\"22:30\""))
        assertEquals(closing, json.decodeFromString(DayClosingJson.serializer(), text).toModel())
    }

    @Test
    fun `campos desconhecidos no JSON sao ignorados sem quebrar a leitura`() {
        val text = """{"calories":100.0,"protein":10.0,"carbs":5.0,"fat":2.0,"campoNovo":"x"}"""

        val macros = json.decodeFromString(MacrosJson.serializer(), text).toModel()

        assertEquals(Macros(100.0, 10.0, 5.0, 2.0), macros)
    }

    @Test
    fun `treino finalizado guarda quais exercicios foram marcados`() {
        val log = WorkoutLog(LocalDate.of(2026, 12, 7), 1, 2, 6, listOf(101, 103))

        val text = json.encodeToString(WorkoutLogJson.serializer(), log.toJson())

        assertEquals(log, json.decodeFromString(WorkoutLogJson.serializer(), text).toModel())
    }

    @Test
    fun `treino salvo antes da lista de exercicios abre com a lista vazia`() {
        val text = """{"date":"2026-12-01","workoutId":1,"completedExercises":6,"totalExercises":6}"""

        val log = json.decodeFromString(WorkoutLogJson.serializer(), text).toModel()

        assertTrue(log.completedExerciseIds.isEmpty())
        assertEquals(6, log.completedExercises)
    }
}
