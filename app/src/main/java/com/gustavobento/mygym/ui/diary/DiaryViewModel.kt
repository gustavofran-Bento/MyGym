package com.gustavobento.mygym.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gustavobento.mygym.data.repository.DiaryRepository
import com.gustavobento.mygym.di.AppContainer
import com.gustavobento.mygym.model.DayClosing
import com.gustavobento.mygym.model.DayResult
import com.gustavobento.mygym.model.DiaryEntry
import com.gustavobento.mygym.model.Macros
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.model.User
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.ui.state.UiState
import com.gustavobento.mygym.util.DateUtils
import com.gustavobento.mygym.util.DayEvaluation
import com.gustavobento.mygym.util.DayEvaluator
import com.gustavobento.mygym.util.Formatters
import com.gustavobento.mygym.util.NutritionCalculator
import com.gustavobento.mygym.util.Validators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

// ===================== Dados que a tela mostra =====================

data class WeekDayItem(val date: LocalDate, val hasEntries: Boolean, val isFuture: Boolean, val isSelected: Boolean)

data class ChartBar(val date: LocalDate, val calories: Double, val isSelected: Boolean, val isFuture: Boolean)

data class MealSection(val mealType: MealType, val entries: List<DiaryEntry>) {
    val calories: Double get() = NutritionCalculator.total(entries).calories
}

/** Tudo o que o Diário precisa para desenhar a tela, já calculado. */
data class DiaryData(
    val user: User,
    val goals: Macros,
    val today: LocalDate,
    val selectedDate: LocalDate,
    val weekRange: String,
    val weekLabel: String,
    val canGoNextWeek: Boolean,
    val weekDays: List<WeekDayItem>,
    val chartBars: List<ChartBar>,
    /** null = semana sem nenhum registro (estado vazio do gráfico). */
    val weekAverageCalories: Double?,
    val daysOnGoal: Int,
    val daysWithData: Int,
    val workoutsThisWeek: Int,
    val consumed: Macros,
    val waterGlasses: Int,
    val meals: List<MealSection>,
    val closing: DayClosing?,
    /** Treino programado para hoje (null = dia de descanso). */
    val todayWorkout: Workout?,
    val workouts: List<Workout>,
) {
    val hasMealsOnSelectedDay: Boolean get() = meals.any { it.entries.isNotEmpty() }
}

/** Janela aberta pelo "Finalizar o dia". */
sealed interface DayDialog {
    /** Ainda falta bastante: pergunta se quer finalizar mesmo assim. */
    data class Confirm(val evaluation: DayEvaluation) : DayDialog

    /** Bateu tudo ou quase: dia salvo, mostra os parabéns. */
    data class Result(val evaluation: DayEvaluation) : DayDialog
}

/** Eventos que acontecem uma vez só (mensagens e navegação). */
sealed interface DiaryEvent {
    data class Message(val text: String) : DiaryEvent
    data class EntryRemoved(val entry: DiaryEntry) : DiaryEvent
    data class OpenWorkout(val workout: Workout) : DiaryEvent
    data object LoggedOut : DiaryEvent
}

/**
 * ViewModel da TELA 2 (Diário). Guarda o dia escolhido, carrega os dados com
 * corrotinas e responde às ações (trocar dia, água, remover alimento,
 * finalizar o dia, criar treino e sair).
 */
class DiaryViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow<UiState<DiaryData>>(UiState.Loading)
    val state: StateFlow<UiState<DiaryData>> = _state.asStateFlow()

    private val _dialog = MutableStateFlow<DayDialog?>(null)
    val dialog: StateFlow<DayDialog?> = _dialog.asStateFlow()

    /** true enquanto uma gravação (água, fechamento…) está em andamento. */
    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = Channel<DiaryEvent>(Channel.BUFFERED)
    val events: Flow<DiaryEvent> = _events.receiveAsFlow()

    private var selectedDate: LocalDate = LocalDate.now()
    private var user: User? = null
    private var loadJob: Job? = null

    // ===================== Carregamento =====================

    /**
     * Carrega (ou recarrega) os dados do dia escolhido.
     * Na primeira vez mostra "carregando"; depois atualiza sem piscar a tela.
     */
    fun load() {
        loadJob?.cancel()
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        loadJob = viewModelScope.launch {
            try {
                container.awaitDemoData()
                val currentUser = user ?: container.authRepository.currentUser()
                if (currentUser == null) {
                    // Sessão perdida: volta para o login
                    _events.send(DiaryEvent.LoggedOut)
                    return@launch
                }
                user = currentUser
                _state.value = UiState.Success(buildData(currentUser))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState.Error("Não foi possível carregar o seu diário.")
            }
        }
    }

    private suspend fun buildData(user: User): DiaryData {
        val today = LocalDate.now()
        val diary = container.diaryRepository
        val workoutsRepo = container.workoutRepository

        val monday = DateUtils.startOfWeek(selectedDate)
        val days = DateUtils.daysOfWeek(monday)
        val weekEntries = diary.entriesBetween(user.id, monday, monday.plusDays(6))
        val goals = NutritionCalculator.dailyGoals(user)

        val caloriesPerDay = days.map { day -> NutritionCalculator.total(weekEntries.filter { it.date == day }).calories }
        val daysWithData = days.filter { day -> weekEntries.any { it.date == day } }
        val average: Double? = if (daysWithData.isEmpty()) {
            null
        } else {
            NutritionCalculator.total(weekEntries).calories / daysWithData.size
        }

        val currentMonday = DateUtils.startOfWeek(today)
        val weekLabel = when (monday) {
            currentMonday -> "Esta semana"
            currentMonday.minusWeeks(1) -> "Semana passada"
            else -> "${(currentMonday.toEpochDay() - monday.toEpochDay()) / 7} semanas atrás"
        }

        val dayEntries = weekEntries.filter { it.date == selectedDate }

        return DiaryData(
            user = user,
            goals = goals,
            today = today,
            selectedDate = selectedDate,
            weekRange = Formatters.weekRange(monday, monday.plusDays(6)),
            weekLabel = weekLabel,
            canGoNextWeek = monday != currentMonday,
            weekDays = days.map { day ->
                WeekDayItem(
                    date = day,
                    hasEntries = weekEntries.any { it.date == day },
                    isFuture = day.isAfter(today),
                    isSelected = day == selectedDate,
                )
            },
            chartBars = days.mapIndexed { index, day ->
                ChartBar(day, caloriesPerDay[index], isSelected = day == selectedDate, isFuture = day.isAfter(today))
            },
            weekAverageCalories = average,
            daysOnGoal = caloriesPerDay.count { isOnGoal(it, goals.calories) },
            daysWithData = daysWithData.size,
            workoutsThisWeek = workoutsRepo.logsBetween(user.id, monday, monday.plusDays(6)).size,
            consumed = NutritionCalculator.total(dayEntries),
            waterGlasses = diary.waterGlasses(user.id, selectedDate),
            meals = MealType.entries.map { meal -> MealSection(meal, dayEntries.filter { it.mealType == meal }) },
            closing = diary.closingFor(user.id, selectedDate),
            todayWorkout = workoutsRepo.workoutFor(user.id, today),
            workouts = workoutsRepo.workouts(user.id),
        )
    }

    // ===================== Filtro da semana =====================

    fun selectDate(date: LocalDate) {
        if (date.isAfter(LocalDate.now())) return
        selectedDate = date
        load()
    }

    fun previousWeek() = selectDate(selectedDate.minusWeeks(1))

    fun nextWeek() {
        val next = selectedDate.plusWeeks(1)
        selectDate(if (next.isAfter(LocalDate.now())) LocalDate.now() else next)
    }

    // ===================== Água =====================

    fun changeWater(amount: Int) {
        val currentUser = user ?: return
        save("Não foi possível atualizar a água.") {
            container.diaryRepository.changeWater(currentUser.id, selectedDate, amount)
        }
    }

    // ===================== Refeições =====================

    fun removeEntry(entry: DiaryEntry) {
        val currentUser = user ?: return
        save("Não foi possível remover o alimento.") {
            container.diaryRepository.removeEntry(currentUser.id, entry.id)
            _events.send(DiaryEvent.EntryRemoved(entry))
        }
    }

    /** "Desfazer" da remoção: o registro volta exatamente igual. */
    fun restoreEntry(entry: DiaryEntry) {
        val currentUser = user ?: return
        save("Não foi possível desfazer.") {
            container.diaryRepository.addEntries(currentUser.id, listOf(entry))
        }
    }

    // ===================== Fechamento do dia =====================

    /**
     * "Finalizar o dia":
     * - bateu tudo ou quase → salva e mostra os parabéns;
     * - falta bastante → pergunta antes de salvar.
     */
    fun finishDay() {
        val currentUser = user ?: return
        save("Não foi possível finalizar o dia.") {
            val evaluation = evaluate(currentUser)
            if (evaluation.result == DayResult.FAR_FROM_GOALS) {
                _dialog.value = DayDialog.Confirm(evaluation)
            } else {
                saveClosing(currentUser, evaluation)
                _dialog.value = DayDialog.Result(evaluation)
            }
        }
    }

    fun confirmFinishDay() {
        val currentUser = user ?: return
        val dialog = _dialog.value as? DayDialog.Confirm ?: return
        _dialog.value = null
        save("Não foi possível finalizar o dia.") {
            saveClosing(currentUser, dialog.evaluation)
            _events.send(DiaryEvent.Message("Dia finalizado e salvo."))
        }
    }

    fun dismissDialog() {
        _dialog.value = null
    }

    private suspend fun evaluate(user: User): DayEvaluation {
        val diary = container.diaryRepository
        val workouts = container.workoutRepository
        return DayEvaluator.evaluate(
            consumed = NutritionCalculator.total(diary.entriesFor(user.id, selectedDate)),
            goals = NutritionCalculator.dailyGoals(user),
            waterGlasses = diary.waterGlasses(user.id, selectedDate),
            waterGoal = DiaryRepository.WATER_GOAL_GLASSES,
            workoutScheduled = workouts.workoutFor(user.id, selectedDate) != null,
            workoutDone = workouts.logsBetween(user.id, selectedDate, selectedDate).isNotEmpty(),
        )
    }

    private suspend fun saveClosing(user: User, evaluation: DayEvaluation) {
        val diary = container.diaryRepository
        val closing = DayClosing(
            date = selectedDate,
            finishedAt = LocalTime.now(),
            consumed = NutritionCalculator.total(diary.entriesFor(user.id, selectedDate)),
            goals = NutritionCalculator.dailyGoals(user),
            waterGlasses = diary.waterGlasses(user.id, selectedDate),
            workoutDone = container.workoutRepository.logsBetween(user.id, selectedDate, selectedDate).isNotEmpty(),
            goalsMet = evaluation.metCount,
            totalGoals = evaluation.checks.size,
            result = evaluation.result,
        )
        diary.saveClosing(user.id, closing)
    }

    // ===================== Treinos =====================

    /**
     * Valida e cria um treino novo. Retorna a mensagem de erro do nome
     * (String?: null = válido) para a janela mostrar embaixo do campo.
     */
    fun createWorkout(name: String, muscleGroup: String): String? {
        val error = Validators.validateWorkoutName(name)
        if (error != null) return error
        val currentUser = user ?: return null
        save("Não foi possível criar o treino.") {
            val muscle = muscleGroup.trim().ifEmpty { "Personalizado" }
            val workout = container.workoutRepository.addWorkout(currentUser.id, name, muscle)
            _events.send(DiaryEvent.OpenWorkout(workout))
        }
        return null
    }

    // ===================== Sair =====================

    fun logout() {
        save("Não foi possível sair.") {
            container.authRepository.logout()
            user = null
            _events.send(DiaryEvent.LoggedOut)
        }
    }

    // ===================== Apoio =====================

    /** Roda uma gravação em corrotina, recarrega a tela e avisa se der erro. */
    private fun save(errorMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                block()
                // Depois de salvar, redesenha com os dados novos (se ainda há usuário logado)
                user?.let { current -> _state.value = UiState.Success(buildData(current)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(DiaryEvent.Message(errorMessage))
            } finally {
                _isSaving.value = false
            }
        }
    }

    companion object {
        /** "Na meta" = entre 90% e 110% das calorias planejadas. */
        fun isOnGoal(calories: Double, goal: Double): Boolean {
            return calories >= goal * 0.9 && calories <= goal * 1.1
        }
    }
}
