package com.gustavobento.mygym.data.repository

import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.data.local.WorkoutJson
import com.gustavobento.mygym.data.local.WorkoutLogJson
import com.gustavobento.mygym.data.local.toJson
import com.gustavobento.mygym.data.local.toModel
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

    private val workoutsSerializer = ListSerializer(WorkoutJson.serializer())
    private val logsSerializer = ListSerializer(WorkoutLogJson.serializer())
    private val mutex = Mutex()

    suspend fun workouts(userId: String): List<Workout> {
        val saved = storage.read(workoutsKey(userId), workoutsSerializer) ?: return WorkoutData.workouts
        return saved.map { it.toModel() }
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
        storage.write(workoutsKey(userId), workoutsSerializer, (workouts + workout).map { it.toJson() })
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
        storage.write(workoutsKey(userId), workoutsSerializer, workouts.map { it.toJson() })
        updated
    }

    // ---------- Histórico ----------

    /**
     * Salva o treino do dia. Se esse treino já tinha sido finalizado na mesma data,
     * o registro antigo é substituído (o treino não é contado duas vezes).
     */
    suspend fun saveLog(userId: String, log: WorkoutLog) = mutex.withLock {
        val others = loadLogs(userId).filterNot { it.date == log.date && it.workoutId == log.workoutId }
        storage.write(logsKey(userId), logsSerializer, (others + log).map { it.toJson() })
    }

    /** Apaga o registro do treino na data (quando o usuário desmarca tudo). */
    suspend fun removeLog(userId: String, date: LocalDate, workoutId: Int) = mutex.withLock {
        val logs = loadLogs(userId).filterNot { it.date == date && it.workoutId == workoutId }
        storage.write(logsKey(userId), logsSerializer, logs.map { it.toJson() })
    }

    /** Registro do treino na data, ou null se ele ainda não foi finalizado nesse dia. */
    suspend fun logFor(userId: String, date: LocalDate, workoutId: Int): WorkoutLog? {
        return loadLogs(userId).find { it.date == date && it.workoutId == workoutId }
    }

    suspend fun logsBetween(userId: String, start: LocalDate, end: LocalDate): List<WorkoutLog> {
        return loadLogs(userId).filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
    }

    private fun workoutsKey(userId: String) = "fichas_$userId"
    private fun logsKey(userId: String) = "treinos_$userId"

    private suspend fun loadLogs(userId: String): List<WorkoutLog> {
        val saved = storage.read(logsKey(userId), logsSerializer) ?: return emptyList()
        return saved.map { it.toModel() }
    }
}
