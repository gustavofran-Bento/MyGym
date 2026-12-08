package com.gustavobento.mygym.data.repository

import com.gustavobento.mygym.data.local.DayClosingJson
import com.gustavobento.mygym.data.local.DiaryEntryJson
import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.data.local.toJson
import com.gustavobento.mygym.data.local.toModel
import com.gustavobento.mygym.model.DayClosing
import com.gustavobento.mygym.model.DiaryEntry
import com.gustavobento.mygym.model.Food
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.util.NutritionCalculator
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.time.LocalDate
import java.util.UUID

/**
 * Diário alimentar (o que foi comido em cada refeição), água e fechamento do dia.
 * Cada usuário tem suas próprias chaves no armazenamento.
 */
class DiaryRepository(private val storage: LocalStorage) {

    private val entriesSerializer = ListSerializer(DiaryEntryJson.serializer())
    private val waterSerializer = MapSerializer(String.serializer(), Int.serializer())
    private val closingsSerializer = MapSerializer(String.serializer(), DayClosingJson.serializer())

    /** Evita que duas gravações ao mesmo tempo sobrescrevam uma à outra. */
    private val mutex = Mutex()

    suspend fun entriesFor(userId: String, date: LocalDate): List<DiaryEntry> {
        return loadEntries(userId).filter { it.date == date }
    }

    /** Registros entre duas datas (inclusive). Usado no resumo semanal. */
    suspend fun entriesBetween(userId: String, start: LocalDate, end: LocalDate): List<DiaryEntry> {
        return loadEntries(userId).filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
    }

    /** Registra uma porção de alimento e já calcula os macros da quantidade. */
    suspend fun addFood(userId: String, date: LocalDate, mealType: MealType, food: Food, grams: Double): DiaryEntry {
        val entry = DiaryEntry(
            id = UUID.randomUUID().toString(),
            date = date,
            mealType = mealType,
            foodName = food.name,
            grams = grams,
            macros = NutritionCalculator.macrosForPortion(food, grams),
        )
        addEntries(userId, listOf(entry))
        return entry
    }

    suspend fun addEntries(userId: String, newEntries: List<DiaryEntry>) = mutex.withLock {
        val entries = loadEntries(userId) + newEntries
        storage.write(entriesKey(userId), entriesSerializer, entries.map { it.toJson() })
    }

    suspend fun removeEntry(userId: String, entryId: String) = mutex.withLock {
        val entries = loadEntries(userId).filter { it.id != entryId }
        storage.write(entriesKey(userId), entriesSerializer, entries.map { it.toJson() })
    }

    // ---------- Água (copos de 250 ml por dia) ----------

    suspend fun waterGlasses(userId: String, date: LocalDate): Int {
        val water = storage.read(waterKey(userId), waterSerializer) ?: return 0
        return water[date.toString()] ?: 0
    }

    /** Soma (ou subtrai) copos e devolve o novo total do dia. */
    suspend fun changeWater(userId: String, date: LocalDate, amount: Int): Int = mutex.withLock {
        val water = storage.read(waterKey(userId), waterSerializer).orEmpty()
        val glasses = ((water[date.toString()] ?: 0) + amount).coerceIn(0, MAX_WATER_GLASSES)
        storage.write(waterKey(userId), waterSerializer, water + (date.toString() to glasses))
        glasses
    }

    suspend fun setWaterGlasses(userId: String, date: LocalDate, glasses: Int) = mutex.withLock {
        val water = storage.read(waterKey(userId), waterSerializer).orEmpty()
        val value = glasses.coerceIn(0, MAX_WATER_GLASSES)
        storage.write(waterKey(userId), waterSerializer, water + (date.toString() to value))
    }

    // ---------- Fechamento do dia ----------

    /** Salva o fechamento do dia. Se o dia já tinha sido finalizado, substitui. */
    suspend fun saveClosing(userId: String, closing: DayClosing) = mutex.withLock {
        val closings = storage.read(closingsKey(userId), closingsSerializer).orEmpty()
        storage.write(closingsKey(userId), closingsSerializer, closings + (closing.date.toString() to closing.toJson()))
    }

    /** Fechamento do dia, ou null se o dia ainda não foi finalizado. */
    suspend fun closingFor(userId: String, date: LocalDate): DayClosing? {
        val closings = storage.read(closingsKey(userId), closingsSerializer) ?: return null
        return closings[date.toString()]?.toModel()
    }

    // ---------- Chaves ----------

    private fun entriesKey(userId: String) = "diario_$userId"
    private fun waterKey(userId: String) = "agua_$userId"
    private fun closingsKey(userId: String) = "fechamentos_$userId"

    private suspend fun loadEntries(userId: String): List<DiaryEntry> {
        val saved = storage.read(entriesKey(userId), entriesSerializer) ?: return emptyList()
        return saved.map { it.toModel() }
    }

    companion object {
        const val MAX_WATER_GLASSES = 20
        const val WATER_GOAL_GLASSES = 8
        const val ML_PER_GLASS = 250
    }
}
