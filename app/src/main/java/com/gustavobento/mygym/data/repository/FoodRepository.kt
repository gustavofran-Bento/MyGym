package com.gustavobento.mygym.data.repository

import com.gustavobento.mygym.data.local.FoodJson
import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.data.local.toJson
import com.gustavobento.mygym.data.local.toModel
import com.gustavobento.mygym.data.mock.FoodCatalog
import com.gustavobento.mygym.model.Food
import com.gustavobento.mygym.model.Macros
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.util.NutritionCalculator
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import java.text.Normalizer
import java.util.UUID

/**
 * Alimentos disponíveis para o usuário: catálogo fixo (TACO) + alimentos
 * que ele mesmo cadastrou (salvos em JSON, por usuário).
 */
class FoodRepository(private val storage: LocalStorage) {

    private val foodsSerializer = ListSerializer(FoodJson.serializer())
    private val mutex = Mutex()

    /** Alimentos do usuário primeiro, depois o catálogo. */
    suspend fun allFoods(userId: String): List<Food> {
        return loadCustomFoods(userId) + FoodCatalog.foods
    }

    /** Busca ignorando maiúsculas e acentos ("feijao" encontra "Feijão"). */
    suspend fun search(userId: String, query: String): List<Food> {
        val cleanQuery = normalize(query)
        if (cleanQuery.isEmpty()) return allFoods(userId)
        return allFoods(userId).filter { normalize(it.name).contains(cleanQuery) }
    }

    /**
     * Lista inicial (busca vazia) de uma refeição:
     * alimentos do usuário → sugestões da refeição → resto do catálogo.
     */
    suspend fun foodsForMeal(userId: String, mealType: MealType): List<Food> {
        val custom = loadCustomFoods(userId)
        val suggested = FoodCatalog.suggestionsFor(mealType)
        val others = FoodCatalog.foods.filter { it !in suggested }
        return custom + suggested + others
    }

    /**
     * Cadastra um alimento novo. As calorias são CALCULADAS automaticamente
     * a partir dos macros informados (P×4 + C×4 + G×9).
     */
    suspend fun addCustomFood(
        userId: String,
        name: String,
        protein: Double,
        carbs: Double,
        fat: Double,
        defaultGrams: Double,
    ): Food = mutex.withLock {
        val calories = NutritionCalculator.caloriesFromMacros(protein, carbs, fat)
        val food = Food(
            id = "custom_" + UUID.randomUUID().toString(),
            name = name.trim(),
            per100g = Macros(calories, protein, carbs, fat),
            defaultGrams = defaultGrams,
            isCustom = true,
        )
        val foods = listOf(food) + loadCustomFoods(userId)
        storage.write(key(userId), foodsSerializer, foods.map { it.toJson() })
        food
    }

    private fun normalize(text: String): String {
        val withoutAccents = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
        return withoutAccents.replace(Regex("\\p{M}"), "")
    }

    private fun key(userId: String) = "alimentos_$userId"

    private suspend fun loadCustomFoods(userId: String): List<Food> {
        val saved = storage.read(key(userId), foodsSerializer) ?: return emptyList()
        return saved.map { it.toModel() }
    }
}
