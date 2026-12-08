package com.gustavobento.mygym.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gustavobento.mygym.di.AppContainer
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.model.WorkoutLog
import com.gustavobento.mygym.ui.state.UiState
import com.gustavobento.mygym.util.Validators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Erros do formulário "Adicionar exercício" (String?: null = campo válido). */
data class ExerciseFormErrors(
    val name: String? = null,
    val sets: String? = null,
    val reps: String? = null,
    val weight: String? = null,
) {
    val hasError: Boolean get() = listOf(name, sets, reps, weight).any { it != null }
}

sealed interface WorkoutDetailEvent {
    data class Finished(val message: String) : WorkoutDetailEvent
    data class Message(val text: String) : WorkoutDetailEvent
}

/**
 * ViewModel da TELA 3 (Detalhe do treino).
 *
 * Estados: carregando → erro (treino não existe) | vazio (sem exercícios) | conteúdo.
 */
class WorkoutDetailViewModel(
    private val container: AppContainer,
    private val workoutId: Int,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Workout>>(UiState.Loading)
    val state: StateFlow<UiState<Workout>> = _state.asStateFlow()

    /** Ids dos exercícios marcados como feitos. Sobrevive à rotação (fica no ViewModel). */
    private val _completedIds = MutableStateFlow<Set<Int>>(emptySet())
    val completedIds: StateFlow<Set<Int>> = _completedIds.asStateFlow()

    /** true quando este treino já foi finalizado hoje (as marcações vêm do registro salvo). */
    private val _finishedToday = MutableStateFlow(false)
    val finishedToday: StateFlow<Boolean> = _finishedToday.asStateFlow()

    /** Nome do treino para o título. Fica null até o treino ser carregado. */
    private val _title = MutableStateFlow<String?>(null)
    val title: StateFlow<String?> = _title.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = Channel<WorkoutDetailEvent>(Channel.BUFFERED)
    val events: Flow<WorkoutDetailEvent> = _events.receiveAsFlow()

    private var userId: String? = null

    init {
        load()
    }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val user = container.authRepository.currentUser()
                if (user == null) {
                    _state.value = UiState.Error("Sua sessão expirou. Entre novamente.")
                    return@launch
                }
                userId = user.id
                // workout(...) devolve Workout?: null quando o id não existe
                val workout: Workout? = container.workoutRepository.workout(user.id, workoutId)
                _title.value = workout?.name

                // Se o treino já foi finalizado hoje, mostra de novo os exercícios marcados
                val todayLog: WorkoutLog? = container.workoutRepository.logFor(user.id, LocalDate.now(), workoutId)
                _finishedToday.value = todayLog != null
                if (todayLog != null) _completedIds.value = todayLog.completedExerciseIds.toSet()
                _state.value = when {
                    workout == null -> UiState.Error("Este treino não existe mais.")
                    workout.isEmpty -> UiState.Empty
                    else -> UiState.Success(workout)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState.Error("Não foi possível carregar o treino.")
            }
        }
    }

    fun toggleExercise(exerciseId: Int) {
        _completedIds.update { ids -> if (exerciseId in ids) ids - exerciseId else ids + exerciseId }
    }

    /**
     * Valida e adiciona um exercício. Devolve os erros para a janela mostrar;
     * se não houver erro, salva em uma corrotina e atualiza a lista.
     */
    fun addExercise(name: String, setsText: String, repsText: String, weightText: String): ExerciseFormErrors {
        val errors = ExerciseFormErrors(
            name = Validators.validateExerciseName(name),
            sets = Validators.validateWholeNumber(setsText, 1, 20),
            reps = Validators.validateWholeNumber(repsText, 1, 100),
            weight = Validators.validateLoad(weightText),
        )
        val currentUserId = userId
        if (errors.hasError || currentUserId == null) return errors

        viewModelScope.launch {
            _isSaving.value = true
            try {
                val updated: Workout? = container.workoutRepository.addExercise(
                    userId = currentUserId,
                    workoutId = workoutId,
                    name = name,
                    sets = Validators.toNumber(setsText).toInt(),
                    repetitions = Validators.toNumber(repsText).toInt(),
                    weightKg = Validators.toNumber(weightText),
                )
                if (updated == null) {
                    _state.value = UiState.Error("Este treino não existe mais.")
                } else {
                    _state.value = UiState.Success(updated)
                    _events.send(WorkoutDetailEvent.Message("Exercício adicionado"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(WorkoutDetailEvent.Message("Não foi possível adicionar o exercício."))
            } finally {
                _isSaving.value = false
            }
        }
        return errors
    }

    /** Salva o treino no histórico e avisa a tela para voltar ao Diário. */
    fun finishWorkout() {
        val workout = (_state.value as? UiState.Success)?.data ?: return
        val currentUserId = userId ?: return
        // Só conta exercícios que ainda existem no treino
        val doneIds = workout.exercises.map { it.id }.filter { it in _completedIds.value }
        val done = doneIds.size
        val total = workout.exercises.size
        if (_isSaving.value) return
        if (done == 0 && !_finishedToday.value) return

        viewModelScope.launch {
            _isSaving.value = true
            try {
                val repository = container.workoutRepository
                val message = if (done == 0) {
                    // Já tinha finalizado hoje e desmarcou tudo: apaga o registro
                    repository.removeLog(currentUserId, LocalDate.now(), workout.id)
                    "Treino desmarcado de hoje."
                } else {
                    repository.saveLog(currentUserId, WorkoutLog(LocalDate.now(), workout.id, done, total, doneIds))
                    if (done == total) "Treino concluído! 💪 Bom trabalho." else "Treino salvo: $done de $total exercícios."
                }
                _events.send(WorkoutDetailEvent.Finished(message))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(WorkoutDetailEvent.Message("Não foi possível salvar o treino."))
            } finally {
                _isSaving.value = false
            }
        }
    }
}
