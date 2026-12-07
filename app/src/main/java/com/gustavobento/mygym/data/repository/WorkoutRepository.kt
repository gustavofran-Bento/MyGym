package com.gustavobento.mygym.data.repository

import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.data.mock.WorkoutData
import com.gustavobento.mygym.model.Exercise
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.model.WorkoutLog
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import java.time.LocalDate

/**
 * Treinos do usuário (salvos em JSON) e histórico de treinos finalizados.
 * Na primeira vez, o usuário recebe as fichas padrão A, B e C (dados mock).
 */
class WorkoutRepository(private val storage: LocalStorage) {

    private val workoutsSerializer = ListSerializer(Workout.serializer())
    private val logsSerializer = ListSerializer(WorkoutLog.serializer())
    private val mutex = Mutex()

    suspend fun workouts(userId: String): List<Workout> {
        return storage.read(workoutsKey(userId), workoutsSerializer) ?: WorkoutData.workouts
    }

    /** Retorna o treino ou null se o id não existir. */
    suspend fun workout(userId: String, id: Int): Workout? {
        return workouts(userId).find { it.id == id }
    }

    /** Treino programado para a data (null = dia de descanso). */
    suspend fun workoutFor(userId: String, date: LocalDate): Workout? {
        val id = WorkoutData.workoutIdFor(date.dayOfWeek) ?: return null
        return workout(userId, id)
    }

    /** Cria um treino novo, vazio. A letra é a próxima da sequência (D, E, F…). */
    suspend fun addWorkout(userId: String, name: String, muscleGroup: String): Workout = mutex.withLock {
        val workouts = workouts(userId)
        val nextId = (workouts.maxOfOrNull { it.id } ?: 0) + 1
        val label = ('A' + workouts.size).toString()
        val workout = Workout(nextId, label, name.trim(), muscleGroup.trim(), emptyList())
        storage.write(workoutsKey(userId), workoutsSerializer, workouts + workout)
        workout
    }

    /** Adiciona um exercício no fim do treino. Como Workout é imutável, criamos uma cópia. */
    suspend fun addExercise(
        userId: String,
        workoutId: Int,
        name: String,
        sets: Int,
        repetitions: Int,
        weightKg: Double,
    ): Workout? = mutex.withLock {
        val workouts = workouts(userId).toMutableList()
        val index = workouts.indexOfFirst { it.id == workoutId }
        if (index == -1) return@withLock null

        val nextExerciseId = (workouts.flatMap { it.exercises }.maxOfOrNull { it.id } ?: 0) + 1
        val exercise = Exercise(nextExerciseId, name.trim(), sets, repetitions, weightKg)
        val updated = workouts[index].copy(exercises = workouts[index].exercises + exercise)
        workouts[index] = updated
        storage.write(workoutsKey(userId), workoutsSerializer, workouts)
        updated
    }

    // ---------- Histórico ----------

    suspend fun saveLog(userId: String, log: WorkoutLog) = mutex.withLock {
        storage.write(logsKey(userId), logsSerializer, loadLogs(userId) + log)
    }

    suspend fun logsBetween(userId: String, start: LocalDate, end: LocalDate): List<WorkoutLog> {
        return loadLogs(userId).filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
    }

    private fun workoutsKey(userId: String) = "fichas_$userId"
    private fun logsKey(userId: String) = "treinos_$userId"

    private suspend fun loadLogs(userId: String): List<WorkoutLog> {
        return storage.read(logsKey(userId), logsSerializer) ?: emptyList()
    }
}
