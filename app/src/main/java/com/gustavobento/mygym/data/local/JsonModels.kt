package com.gustavobento.mygym.data.local

import com.gustavobento.mygym.model.DayClosing
import com.gustavobento.mygym.model.DayResult
import com.gustavobento.mygym.model.DiaryEntry
import com.gustavobento.mygym.model.Exercise
import com.gustavobento.mygym.model.Food
import com.gustavobento.mygym.model.Goal
import com.gustavobento.mygym.model.Macros
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.model.Sex
import com.gustavobento.mygym.model.User
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.model.WorkoutLog
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

/*
 * Modelos usados SÓ para salvar e ler o JSON (camada de dados).
 *
 * As classes do pacote `model` (domínio) não sabem nada de JSON. Aqui ficam as
 * versões "@Serializable" e as funções que convertem de um para o outro:
 * - toJson(): modelo do domínio → modelo do JSON (para salvar)
 * - toModel(): modelo do JSON → modelo do domínio (depois de ler)
 *
 * Datas e enums são guardados como texto ("2026-12-06", "LUNCH").
 */

@Serializable
data class MacrosJson(
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

fun Macros.toJson() = MacrosJson(calories, protein, carbs, fat)
fun MacrosJson.toModel() = Macros(calories, protein, carbs, fat)

// ---------- Usuário ----------

@Serializable
data class UserJson(
    val id: String,
    val name: String,
    val email: String,
    val sex: String,
    val age: Int,
    val weightKg: Double,
    val heightCm: Double,
    val goal: String,
)

fun User.toJson() = UserJson(id, name, email, sex.name, age, weightKg, heightCm, goal.name)

fun UserJson.toModel() = User(
    id = id,
    name = name,
    email = email,
    sex = Sex.valueOf(sex),
    age = age,
    weightKg = weightKg,
    heightCm = heightCm,
    goal = Goal.valueOf(goal),
)

/** Conta salva: dados do usuário + salt + hash da senha (nunca a senha). */
@Serializable
data class AccountJson(
    val user: UserJson,
    val salt: String,
    val passwordHash: String,
)

// ---------- Alimentos e diário ----------

@Serializable
data class FoodJson(
    val id: String,
    val name: String,
    val per100g: MacrosJson,
    val defaultGrams: Double,
)

fun Food.toJson() = FoodJson(id, name, per100g.toJson(), defaultGrams)

/** Só alimentos cadastrados pelo usuário são salvos, por isso isCustom = true. */
fun FoodJson.toModel() = Food(id, name, per100g.toModel(), defaultGrams, isCustom = true)

@Serializable
data class DiaryEntryJson(
    val id: String,
    val date: String,
    val mealType: String,
    val foodName: String,
    val grams: Double,
    val macros: MacrosJson,
)

fun DiaryEntry.toJson() = DiaryEntryJson(id, date.toString(), mealType.name, foodName, grams, macros.toJson())

fun DiaryEntryJson.toModel() = DiaryEntry(
    id = id,
    date = LocalDate.parse(date),
    mealType = MealType.valueOf(mealType),
    foodName = foodName,
    grams = grams,
    macros = macros.toModel(),
)

@Serializable
data class DayClosingJson(
    val date: String,
    val finishedAt: String,
    val consumed: MacrosJson,
    val goals: MacrosJson,
    val waterGlasses: Int,
    val workoutDone: Boolean,
    val goalsMet: Int,
    val totalGoals: Int,
    val result: String,
)

fun DayClosing.toJson() = DayClosingJson(
    date = date.toString(),
    finishedAt = finishedAt.toString(),
    consumed = consumed.toJson(),
    goals = goals.toJson(),
    waterGlasses = waterGlasses,
    workoutDone = workoutDone,
    goalsMet = goalsMet,
    totalGoals = totalGoals,
    result = result.name,
)

fun DayClosingJson.toModel() = DayClosing(
    date = LocalDate.parse(date),
    finishedAt = LocalTime.parse(finishedAt),
    consumed = consumed.toModel(),
    goals = goals.toModel(),
    waterGlasses = waterGlasses,
    workoutDone = workoutDone,
    goalsMet = goalsMet,
    totalGoals = totalGoals,
    result = DayResult.valueOf(result),
)

// ---------- Treinos ----------

@Serializable
data class ExerciseJson(
    val id: Int,
    val name: String,
    val sets: Int,
    val repetitions: Int,
    val weightKg: Double,
    val notes: String? = null,
)

fun Exercise.toJson() = ExerciseJson(id, name, sets, repetitions, weightKg, notes)
fun ExerciseJson.toModel() = Exercise(id, name, sets, repetitions, weightKg, notes)

@Serializable
data class WorkoutJson(
    val id: Int,
    val label: String,
    val name: String,
    val muscleGroup: String,
    val exercises: List<ExerciseJson>,
)

fun Workout.toJson() = WorkoutJson(id, label, name, muscleGroup, exercises.map { it.toJson() })
fun WorkoutJson.toModel() = Workout(id, label, name, muscleGroup, exercises.map { it.toModel() })

@Serializable
data class WorkoutLogJson(
    val date: String,
    val workoutId: Int,
    val completedExercises: Int,
    val totalExercises: Int,
    // Registros antigos não têm este campo: nesse caso a lista começa vazia
    val completedExerciseIds: List<Int> = emptyList(),
)

fun WorkoutLog.toJson() =
    WorkoutLogJson(date.toString(), workoutId, completedExercises, totalExercises, completedExerciseIds)
fun WorkoutLogJson.toModel() =
    WorkoutLog(LocalDate.parse(date), workoutId, completedExercises, totalExercises, completedExerciseIds)
