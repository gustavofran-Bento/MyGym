package com.gustavobento.mygym.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gustavobento.mygym.di.AppContainer
import com.gustavobento.mygym.model.Food
import com.gustavobento.mygym.model.Macros
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.ui.state.UiState
import com.gustavobento.mygym.util.NutritionCalculator
import com.gustavobento.mygym.util.Validators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

/** Alimento escolhido + quantidade digitada (o cálculo da porção é feito na hora). */
data class FoodSelection(
    val food: Food,
    val gramsText: String,
    val gramsError: String?,
) {
    /** Gramas válidos ou null (campo vazio/inválido). */
    val grams: Double?
        get() = if (Validators.validateGrams(gramsText) == null) Validators.parseNumber(gramsText) else null

    /** Macros da porção; com quantidade inválida mostra zero. */
    val portion: Macros
        get() = NutritionCalculator.macrosForPortion(food, grams ?: 0.0)
}

/** Erros do formulário "Novo alimento" (String?: null = válido). */
data class NewFoodErrors(
    val name: String? = null,
    val protein: String? = null,
    val carbs: String? = null,
    val fat: String? = null,
    val portion: String? = null,
) {
    val hasError: Boolean get() = listOf(name, protein, carbs, fat, portion).any { it != null }
}

sealed interface AddFoodEvent {
    data class Added(val message: String) : AddFoodEvent
    data class Message(val text: String) : AddFoodEvent
}

/**
 * ViewModel da TELA 4 (Adicionar alimento).
 * A busca roda em corrotina com um pequeno atraso (debounce): só pesquisa
 * quando o usuário para de digitar, e cancela a busca anterior.
 */
class AddFoodViewModel(
    private val container: AppContainer,
    private val date: LocalDate,
    private val mealType: MealType,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _foods = MutableStateFlow<UiState<List<Food>>>(UiState.Loading)
    val foods: StateFlow<UiState<List<Food>>> = _foods.asStateFlow()

    private val _selection = MutableStateFlow<FoodSelection?>(null)
    val selection: StateFlow<FoodSelection?> = _selection.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = Channel<AddFoodEvent>(Channel.BUFFERED)
    val events: Flow<AddFoodEvent> = _events.receiveAsFlow()

    private var userId: String? = null
    private var searchJob: Job? = null

    init {
        search(immediate = true)
    }

    fun onQueryChange(text: String) {
        _query.value = text
        search(immediate = false)
    }

    /** Busca os alimentos. Também é o "Tentar novamente" do estado de erro. */
    fun search(immediate: Boolean = true) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (!immediate) delay(SEARCH_DELAY)
            _foods.value = UiState.Loading
            try {
                val id = userId ?: container.authRepository.currentUser()?.id
                if (id == null) {
                    _foods.value = UiState.Error("Sua sessão expirou. Entre novamente.")
                    return@launch
                }
                userId = id
                val text = _query.value
                val result = if (text.isBlank()) {
                    container.foodRepository.foodsForMeal(id, mealType)
                } else {
                    container.foodRepository.search(id, text)
                }
                _foods.value = if (result.isEmpty()) UiState.Empty else UiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _foods.value = UiState.Error("Não foi possível carregar os alimentos.")
            }
        }
    }

    fun selectFood(food: Food) {
        _selection.value = FoodSelection(food, gramsToText(food.defaultGrams), gramsError = null)
    }

    fun clearSelection() {
        _selection.value = null
    }

    fun onGramsChange(text: String) {
        _selection.update { current ->
            current?.copy(
                gramsText = text,
                gramsError = if (text.isEmpty()) null else Validators.validateGrams(text),
            )
        }
    }

    fun addToDiary() {
        val current = _selection.value ?: return
        val id = userId ?: return
        val error = Validators.validateGrams(current.gramsText)
        if (error != null) {
            _selection.value = current.copy(gramsError = error)
            return
        }
        val grams = current.grams ?: return

        viewModelScope.launch {
            _isSaving.value = true
            try {
                container.diaryRepository.addFood(id, date, mealType, current.food, grams)
                _events.send(AddFoodEvent.Added("${current.food.name} adicionado ao ${mealType.label}"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(AddFoodEvent.Message("Não foi possível adicionar. Tente novamente."))
            } finally {
                _isSaving.value = false
            }
        }
    }

    /** Valida e cadastra um alimento novo; se der certo, ele já fica selecionado. */
    fun createFood(name: String, protein: String, carbs: String, fat: String, portion: String): NewFoodErrors {
        var errors = NewFoodErrors(
            name = Validators.validateFoodName(name),
            protein = Validators.validateMacroPer100g(protein),
            carbs = Validators.validateMacroPer100g(carbs),
            fat = Validators.validateMacroPer100g(fat),
            portion = Validators.validateGrams(portion),
        )
        if (!errors.hasError) {
            // Em 100 g, proteína + carboidrato + gordura não passam de 100 g
            val sumError = Validators.validateMacroSum(
                Validators.toNumber(protein),
                Validators.toNumber(carbs),
                Validators.toNumber(fat),
            )
            if (sumError != null) errors = errors.copy(fat = sumError)
        }
        val id = userId
        if (errors.hasError || id == null) return errors

        viewModelScope.launch {
            try {
                val food = container.foodRepository.addCustomFood(
                    userId = id,
                    name = name,
                    protein = Validators.toNumber(protein),
                    carbs = Validators.toNumber(carbs),
                    fat = Validators.toNumber(fat),
                    defaultGrams = Validators.toNumber(portion),
                )
                _query.value = ""
                search(immediate = true)
                selectFood(food)
                _events.send(AddFoodEvent.Message("${food.name} cadastrado"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(AddFoodEvent.Message("Não foi possível salvar o alimento."))
            }
        }
        return errors
    }

    companion object {
        /** Espera o usuário parar de digitar antes de buscar. */
        private val SEARCH_DELAY = 300.milliseconds

        /** 150.0 → "150"; 22.5 → "22,5" (sem separador de milhar, para o campo de texto). */
        fun gramsToText(value: Double): String {
            return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString().replace('.', ',')
        }
    }
}
