package com.gustavobento.mygym.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import com.gustavobento.mygym.R
import com.gustavobento.mygym.model.Exercise
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.ui.components.EmptyState
import com.gustavobento.mygym.ui.components.ErrorState
import com.gustavobento.mygym.ui.components.LoadingState
import com.gustavobento.mygym.ui.components.MgCard
import com.gustavobento.mygym.ui.components.MgIcon
import com.gustavobento.mygym.ui.components.MgTextField
import com.gustavobento.mygym.ui.components.PrimaryButton
import com.gustavobento.mygym.ui.components.StatBox
import com.gustavobento.mygym.ui.state.UiState
import com.gustavobento.mygym.ui.state.appViewModel
import com.gustavobento.mygym.ui.theme.MgColors
import com.gustavobento.mygym.util.Formatters

/**
 * TELA 3 — Detalhe do treino.
 * Recebe o id e o nome do treino pela chave de navegação (WorkoutDetailKey).
 */
@Composable
fun WorkoutDetailScreen(
    workoutId: Int,
    onBack: () -> Unit,
    onFinished: (message: String) -> Unit,
    viewModel: WorkoutDetailViewModel = appViewModel { WorkoutDetailViewModel(it, workoutId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val completedIds by viewModel.completedIds.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val finishedToday by viewModel.finishedToday.collectAsStateWithLifecycle()
    val workoutName by viewModel.title.collectAsStateWithLifecycle()

    var showAddExercise by rememberSaveable { mutableStateOf(false) }
    var inlineMessage by remember { mutableStateOf<String?>(null) }
    val currentOnFinished by rememberUpdatedState(onFinished)

    // A mensagem some sozinha depois de alguns segundos
    LaunchedEffect(inlineMessage) {
        if (inlineMessage != null) {
            delay(3.seconds)
            inlineMessage = null
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WorkoutDetailEvent.Finished -> currentOnFinished(event.message)
                is WorkoutDetailEvent.Message -> inlineMessage = event.text
            }
        }
    }

    // O nome é String?: enquanto o treino não carrega (ou se não existir), mostra "Treino"
    val title = workoutName?.takeIf { it.isNotBlank() } ?: "Treino"
    val workout: Workout? = (state as? UiState.Success)?.data
    val done = completedIds.size
    val total = workout?.exercises?.size ?: 0

    Scaffold(
        containerColor = MgColors.Background,
        topBar = { DetailTopBar(title = title, onBack = onBack) },
        bottomBar = {
            // A barra de "Finalizar" só faz sentido quando há exercícios
            if (workout != null) {
                Surface(color = MgColors.Surface) {
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(16.dp),
                    ) {
                        inlineMessage?.let { Text(it, color = MgColors.TextSecondary, modifier = Modifier.padding(bottom = 8.dp)) }
                        if (finishedToday) {
                            Text(
                                "✅ Treino já finalizado hoje. Você pode alterar as marcações e salvar de novo.",
                                color = MgColors.Primary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        val buttonText = when {
                            finishedToday && done == 0 -> "DESMARCAR TREINO DE HOJE"
                            finishedToday -> "SALVAR ALTERAÇÕES ($done de $total)"
                            done == total -> "FINALIZAR TREINO"
                            else -> "FINALIZAR ($done de $total)"
                        }
                        PrimaryButton(
                            text = buttonText,
                            onClick = viewModel::finishWorkout,
                            enabled = done > 0 || finishedToday,
                            isLoading = isSaving,
                        )
                    }
                }
            }
        },
    ) { padding ->
        when (val current = state) {
            UiState.Loading -> LoadingState("Carregando treino…", Modifier.padding(padding))
            is UiState.Error -> ErrorState(
                message = current.message,
                modifier = Modifier.padding(padding),
                actionText = "Voltar",
                onAction = onBack,
            )
            UiState.Empty -> EmptyState(
                emoji = "🏋️",
                title = "Nenhum exercício ainda",
                message = "Adicione os exercícios deste treino para começar.",
                modifier = Modifier
                    .padding(padding)
                    .padding(top = 48.dp),
                action = {
                    PrimaryButton(text = "Adicionar exercício", onClick = { showAddExercise = true })
                },
            )
            is UiState.Success -> WorkoutContent(
                workout = current.data,
                completedIds = completedIds,
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                onToggle = viewModel::toggleExercise,
                onAddExercise = { showAddExercise = true },
            )
        }
    }

    if (showAddExercise) {
        AddExerciseDialog(
            onAdd = { name, sets, reps, weight ->
                val errors = viewModel.addExercise(name, sets, reps, weight)
                if (!errors.hasError) showAddExercise = false
                errors
            },
            onDismiss = { showAddExercise = false },
        )
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            MgIcon(R.drawable.ic_arrow_back, "Voltar")
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MgColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WorkoutContent(
    workout: Workout,
    completedIds: Set<Int>,
    contentPadding: PaddingValues,
    onToggle: (Int) -> Unit,
    onAddExercise: () -> Unit,
) {
    val done = completedIds.size
    val total = workout.exercises.size
    val percent = if (total == 0) 0 else done * 100 / total

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = MgColors.PrimaryContainer, modifier = Modifier.size(52.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(workout.label, color = MgColors.Primary, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(workout.muscleGroup, style = MaterialTheme.typography.titleMedium, color = MgColors.TextPrimary)
                    Text("$total exercícios • ~${workout.estimatedMinutes} min", color = MgColors.TextSecondary)
                }
            }
        }
        item(key = "stats") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox(total.toString(), "exercícios", Modifier.weight(1f))
                StatBox(workout.totalSets.toString(), "séries", Modifier.weight(1f))
                StatBox(Formatters.integer(workout.totalVolumeKg), "kg de volume", Modifier.weight(1f))
            }
        }
        item(key = "progress") {
            MgCard {
                Row {
                    Text("$done de $total concluídos", color = MgColors.TextPrimary, modifier = Modifier.weight(1f))
                    Text("$percent%", color = MgColors.Primary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MgColors.Primary,
                    trackColor = MgColors.SurfaceHigh,
                )
            }
        }
        itemsIndexed(workout.exercises, key = { _, exercise -> exercise.id }) { index, exercise ->
            ExerciseCard(
                exercise = exercise,
                number = index + 1,
                isDone = exercise.id in completedIds,
                onClick = { onToggle(exercise.id) },
            )
        }
        item(key = "add") {
            OutlinedButton(
                onClick = onAddExercise,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                MgIcon(R.drawable.ic_add, null, tint = MgColors.Primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Adicionar exercício", color = MgColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ExerciseCard(exercise: Exercise, number: Int, isDone: Boolean, onClick: () -> Unit) {
    val setsReps = "${exercise.sets} séries × ${exercise.repetitions} reps"
    val weight = if (exercise.isBodyweight) "Peso corporal" else "${Formatters.number(exercise.weightKg)} kg"
    val status = if (isDone) "Concluído" else "Pendente"
    // notes é String?: só aparece quando existe e não está em branco
    val notes: String? = exercise.notes?.takeIf { it.isNotBlank() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "${exercise.name}, $setsReps, $weight. $status. Toque para alternar."
            },
        shape = RoundedCornerShape(18.dp),
        color = MgColors.Surface,
        border = BorderStroke(1.dp, if (isDone) MgColors.Primary else MgColors.Outline),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MgColors.SurfaceHigh, modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(number.toString(), color = MgColors.TextSecondary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    exercise.name,
                    color = if (isDone) MgColors.TextSecondary else MgColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                )
                Text("$setsReps • $weight", color = MgColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                if (notes != null) {
                    Text("💡 $notes", color = MgColors.Carbs, style = MaterialTheme.typography.bodySmall)
                }
            }
            MgIcon(
                icon = if (isDone) R.drawable.ic_check_circle else R.drawable.ic_circle_outline,
                contentDescription = null,
                tint = if (isDone) MgColors.Primary else MgColors.TextDisabled,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/** Janela "Adicionar exercício". [onAdd] devolve os erros de validação. */
@Composable
private fun AddExerciseDialog(
    onAdd: (name: String, sets: String, reps: String, weight: String) -> ExerciseFormErrors,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf("3") }
    var reps by rememberSaveable { mutableStateOf("12") }
    var weight by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf(ExerciseFormErrors()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MgColors.Surface,
        title = { Text("Adicionar exercício") },
        text = {
            Column {
                MgTextField(
                    value = name,
                    onValueChange = { name = it; errors = errors.copy(name = null) },
                    label = "Exercício",
                    error = errors.name,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MgTextField(
                        value = sets,
                        onValueChange = { sets = it; errors = errors.copy(sets = null) },
                        label = "Séries",
                        error = errors.sets,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    MgTextField(
                        value = reps,
                        onValueChange = { reps = it; errors = errors.copy(reps = null) },
                        label = "Reps",
                        error = errors.reps,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
                MgTextField(
                    value = weight,
                    onValueChange = { weight = it; errors = errors.copy(weight = null) },
                    label = "Carga (kg)",
                    error = errors.weight,
                    supportingText = "Use 0 para peso corporal",
                    keyboardType = KeyboardType.Decimal,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { errors = onAdd(name, sets, reps, weight) }) {
                Text("Adicionar", color = MgColors.Primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
