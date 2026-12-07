package com.gustavobento.mygym.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gustavobento.mygym.R
import com.gustavobento.mygym.data.repository.DiaryRepository
import com.gustavobento.mygym.model.DayResult
import com.gustavobento.mygym.model.DiaryEntry
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.model.Workout
import com.gustavobento.mygym.ui.components.AppMessenger
import com.gustavobento.mygym.ui.components.ErrorState
import com.gustavobento.mygym.ui.components.LoadingState
import com.gustavobento.mygym.ui.components.MgCard
import com.gustavobento.mygym.ui.components.MgIcon
import com.gustavobento.mygym.ui.components.MgTextField
import com.gustavobento.mygym.ui.components.PrimaryButton
import com.gustavobento.mygym.ui.components.SectionTitle
import com.gustavobento.mygym.ui.components.StatBox
import com.gustavobento.mygym.ui.state.UiState
import com.gustavobento.mygym.ui.state.appViewModel
import com.gustavobento.mygym.ui.theme.MgColors
import com.gustavobento.mygym.util.DayEvaluation
import com.gustavobento.mygym.util.Formatters
import com.gustavobento.mygym.util.NutritionCalculator
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * TELA 2 — Diário (tela principal), feita com uma LazyColumn:
 * cabeçalho → semana (LazyRow) → gráfico → resumo do dia → água →
 * refeições → finalizar o dia → treinos.
 */
@Composable
fun DiaryScreen(
    messenger: AppMessenger,
    onOpenWorkout: (Workout) -> Unit,
    onAddFood: (LocalDate, MealType) -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: DiaryViewModel = appViewModel { DiaryViewModel(it) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dialog by viewModel.dialog.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var showNewWorkout by rememberSaveable { mutableStateOf(false) }
    var showLogout by rememberSaveable { mutableStateOf(false) }

    val currentOnOpenWorkout by rememberUpdatedState(onOpenWorkout)
    val currentOnLoggedOut by rememberUpdatedState(onLoggedOut)

    // Toda vez que o Diário volta a aparecer (ex.: depois de adicionar alimento), recarrega
    LaunchedEffect(Unit) { viewModel.load() }

    // Eventos únicos vindos do ViewModel
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DiaryEvent.Message -> messenger.show(event.text)
                is DiaryEvent.EntryRemoved -> messenger.showWithAction(
                    message = "${event.entry.foodName} removido",
                    actionLabel = "Desfazer",
                ) { viewModel.restoreEntry(event.entry) }
                is DiaryEvent.OpenWorkout -> currentOnOpenWorkout(event.workout)
                DiaryEvent.LoggedOut -> currentOnLoggedOut()
            }
        }
    }

    Scaffold(containerColor = MgColors.Background) { padding ->
        // Feedback para cada estado da operação assíncrona de carregamento
        when (val current = state) {
            UiState.Loading -> LoadingState("Carregando seu diário…", Modifier.padding(padding))
            is UiState.Error -> ErrorState(
                message = current.message,
                modifier = Modifier.padding(padding),
                onAction = viewModel::load,
            )
            UiState.Empty -> Unit // o Diário sempre tem conteúdo (vazios são tratados por seção)
            is UiState.Success -> DiaryContent(
                data = current.data,
                isSaving = isSaving,
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = padding.calculateTopPadding() + 12.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                onLogout = { showLogout = true },
                onPreviousWeek = viewModel::previousWeek,
                onNextWeek = viewModel::nextWeek,
                onSelectDate = viewModel::selectDate,
                onWater = viewModel::changeWater,
                onAddFood = { meal -> onAddFood(current.data.selectedDate, meal) },
                onRemoveEntry = viewModel::removeEntry,
                onFinishDay = viewModel::finishDay,
                onOpenWorkout = onOpenWorkout,
                onNewWorkout = { showNewWorkout = true },
            )
        }
    }

    // ---------- Janelas ----------

    when (val current = dialog) {
        is DayDialog.Confirm -> DayResultDialog(
            evaluation = current.evaluation,
            emoji = "⚠️",
            title = "Tem certeza que deseja finalizar?",
            message = "Ainda falta bastante para concluir suas metas de hoje.",
            confirmText = "Finalizar mesmo assim",
            onConfirm = viewModel::confirmFinishDay,
            dismissText = "Continuar registrando",
            onDismiss = viewModel::dismissDialog,
        )
        is DayDialog.Result -> {
            val allMet = current.evaluation.result == DayResult.ALL_GOALS_MET
            DayResultDialog(
                evaluation = current.evaluation,
                emoji = if (allMet) "🏆" else "💪",
                title = if (allMet) "Parabéns! Você bateu todas as suas metas!" else "Parabéns! Hoje faltou só um pouco!",
                message = if (allMet) "Dia perfeito. Seu dia foi salvo — continue assim!" else "Você ficou muito perto das metas. Seu dia foi salvo.",
                confirmText = "Fechar",
                onConfirm = viewModel::dismissDialog,
                dismissText = null,
                onDismiss = viewModel::dismissDialog,
            )
        }
        null -> Unit
    }

    if (showNewWorkout) {
        NewWorkoutDialog(
            onCreate = { name, muscle ->
                val error = viewModel.createWorkout(name, muscle)
                if (error == null) showNewWorkout = false
                error
            },
            onDismiss = { showNewWorkout = false },
        )
    }

    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("Sair da conta?") },
            text = { Text("Seus registros continuam salvos neste celular.") },
            confirmButton = {
                TextButton(onClick = {
                    showLogout = false
                    viewModel.logout()
                }) { Text("Sair", color = MgColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) { Text("Cancelar") }
            },
            containerColor = MgColors.Surface,
        )
    }
}

@Composable
private fun DiaryContent(
    data: DiaryData,
    isSaving: Boolean,
    contentPadding: PaddingValues,
    onLogout: () -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onWater: (Int) -> Unit,
    onAddFood: (MealType) -> Unit,
    onRemoveEntry: (DiaryEntry) -> Unit,
    onFinishDay: () -> Unit,
    onOpenWorkout: (Workout) -> Unit,
    onNewWorkout: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") { DiaryHeader(data, onLogout) }
        item(key = "week") { WeekSelector(data, onPreviousWeek, onNextWeek, onSelectDate) }
        item(key = "chart") { WeekSummaryCard(data, onSelectDate) }

        item(key = "day_title") {
            Text(
                text = Formatters.relativeDate(data.selectedDate, data.today),
                style = MaterialTheme.typography.titleLarge,
                color = MgColors.TextPrimary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "day_summary") { DaySummaryCard(data) }
        item(key = "water") { WaterCard(data.waterGlasses, isSaving, onWater) }

        item(key = "meals_title") { SectionTitle("Refeições", Modifier.padding(top = 8.dp)) }
        items(data.meals, key = { it.mealType.name }) { meal ->
            MealCard(meal, onAdd = { onAddFood(meal.mealType) }, onRemove = onRemoveEntry)
        }

        item(key = "closing") { ClosingCard(data, isSaving, onFinishDay) }

        item(key = "workouts_title") {
            Column(Modifier.padding(top = 8.dp)) {
                SectionTitle("Treinos")
                Spacer(Modifier.height(4.dp))
                // Treino de hoje é opcional (Workout?): null = descanso
                val today = data.todayWorkout
                Text(
                    text = if (today == null) "Hoje: dia de descanso 😴" else "Hoje: Treino ${today.label} — ${today.name}",
                    color = MgColors.TextSecondary,
                )
            }
        }
        items(data.workouts, key = { "workout_${it.id}" }) { workout ->
            WorkoutCard(workout, isToday = workout.id == data.todayWorkout?.id, onClick = { onOpenWorkout(workout) })
        }
        item(key = "new_workout") {
            OutlinedButton(
                onClick = onNewWorkout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                MgIcon(R.drawable.ic_add, null, tint = MgColors.Primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Novo treino", color = MgColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ===================== 1. Cabeçalho =====================

@Composable
private fun DiaryHeader(data: DiaryData, onLogout: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(Formatters.fullDate(data.today), color = MgColors.TextSecondary)
            Text(
                "Olá, ${data.user.firstName}! 👋",
                style = MaterialTheme.typography.headlineMedium,
                color = MgColors.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(50), color = MgColors.PrimaryContainer) {
                Text(
                    "🎯 ${data.user.goal.label} • ${Formatters.integer(data.goals.calories)} kcal/dia",
                    color = MgColors.Primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        IconButton(onClick = onLogout) {
            MgIcon(R.drawable.ic_logout, contentDescription = "Sair da conta", tint = MgColors.Error)
        }
    }
}

// ===================== 2. Filtro semanal (LazyRow) =====================

@Composable
private fun WeekSelector(
    data: DiaryData,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) {
                MgIcon(R.drawable.ic_chevron_left, "Semana anterior")
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(data.weekRange, style = MaterialTheme.typography.titleMedium, color = MgColors.TextPrimary)
                Text(data.weekLabel, color = MgColors.Primary, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onNext, enabled = data.canGoNextWeek) {
                MgIcon(
                    R.drawable.ic_chevron_right,
                    "Próxima semana",
                    tint = if (data.canGoNextWeek) MgColors.TextPrimary else MgColors.TextDisabled,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            items(data.weekDays, key = { it.date.toEpochDay() }) { day ->
                WeekDayChip(day, onClick = { onSelect(day.date) })
            }
        }
    }
}

@Composable
private fun WeekDayChip(day: WeekDayItem, onClick: () -> Unit) {
    val background = if (day.isSelected) MgColors.Primary else MgColors.Surface
    val textColor = if (day.isSelected) MgColors.OnPrimary else MgColors.TextPrimary
    val description = Formatters.fullDate(day.date) + if (day.hasEntries) ", com registros" else ""
    Column(
        modifier = Modifier
            .width(44.dp)
            .alpha(if (day.isFuture) 0.35f else 1f)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(enabled = !day.isFuture, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(Formatters.dayShort(day.date.dayOfWeek), color = textColor, fontSize = 12.sp)
        Text(day.date.dayOfMonth.toString(), color = textColor, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(if (day.hasEntries) textColor else Color.Transparent),
        )
    }
}

// ===================== 3. Resumo da semana + gráfico =====================

@Composable
private fun WeekSummaryCard(data: DiaryData, onSelect: (LocalDate) -> Unit) {
    MgCard {
        SectionTitle("Resumo da semana")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Média é Double?: null quando a semana ainda não tem registros
            val average = data.weekAverageCalories
            StatBox(average?.let { Formatters.integer(it) } ?: "—", "kcal/dia", Modifier.weight(1f))
            StatBox(
                if (data.daysWithData == 0) "—" else "${data.daysOnGoal} de ${data.daysWithData}",
                "dias na meta",
                Modifier.weight(1f),
            )
            StatBox(data.workoutsThisWeek.toString(), "treinos", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))

        if (data.weekAverageCalories == null) {
            // Estado VAZIO do gráfico
            Text(
                "Nenhuma refeição registrada nesta semana",
                color = MgColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
            )
        } else {
            CaloriesChart(data, onSelect)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Linha: sua meta de ${Formatters.integer(data.goals.calories)} kcal por dia",
            color = MgColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Gráfico de barras: altura proporcional às calorias do dia; linha = meta. */
@Composable
private fun CaloriesChart(data: DiaryData, onSelect: (LocalDate) -> Unit) {
    val goal = data.goals.calories
    val maxValue = maxOf(goal * 1.25, data.chartBars.maxOfOrNull { it.calories } ?: 0.0, 1.0)
    val chartHeight = 120.dp
    val description = "Gráfico de calorias da semana. " + data.chartBars.joinToString(". ") {
        "${Formatters.dayShort(it.date.dayOfWeek)}: ${Formatters.integer(it.calories)} kcal"
    }

    Column(Modifier.semantics { contentDescription = description }) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(chartHeight),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom,
            ) {
                for (bar in data.chartBars) {
                    val color = when {
                        bar.calories <= 0.0 -> MgColors.SurfaceHigh
                        DiaryViewModel.isOnGoal(bar.calories, goal) -> MgColors.Primary
                        bar.calories > goal -> MgColors.Error
                        else -> MgColors.Carbs
                    }
                    val fraction = (bar.calories / maxValue).toFloat().coerceIn(0.03f, 1f)
                    Box(
                        Modifier
                            .width(22.dp)
                            .fillMaxHeight(fraction)
                            .alpha(if (bar.isSelected) 1f else 0.75f)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(color)
                            .clickable(enabled = !bar.isFuture) { onSelect(bar.date) },
                    )
                }
            }
            // Linha da meta na altura proporcional ao valor da meta
            val goalOffset = chartHeight * (goal / maxValue).toFloat()
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = goalOffset)
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(MgColors.TextSecondary.copy(alpha = 0.6f)),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (bar in data.chartBars) {
                Text(
                    Formatters.dayLetter(bar.date.dayOfWeek),
                    color = if (bar.isSelected) MgColors.Primary else MgColors.TextSecondary,
                    fontWeight = if (bar.isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.width(22.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(MgColors.Primary, "Na meta")
            LegendDot(MgColors.Carbs, "Abaixo")
            LegendDot(MgColors.Error, "Acima")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(label, color = MgColors.TextSecondary, fontSize = 12.sp)
    }
}

// ===================== 4. Resumo do dia =====================

@Composable
private fun DaySummaryCard(data: DiaryData) {
    val goals = data.goals
    val consumed = data.consumed
    val remaining = goals.calories - consumed.calories
    val percent = NutritionCalculator.percent(consumed.calories, goals.calories)

    MgCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clearAndSetSemantics {
                        contentDescription = "Calorias: ${Formatters.integer(consumed.calories)} de " +
                            "${Formatters.integer(goals.calories)}, $percent por cento"
                    },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.fillMaxSize(),
                    color = if (remaining < 0) MgColors.Error else MgColors.Primary,
                    strokeWidth = 10.dp,
                    trackColor = MgColors.SurfaceHigh,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        Formatters.integer(consumed.calories),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MgColors.TextPrimary,
                    )
                    Text("kcal", color = MgColors.TextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.width(20.dp))
            Column {
                Text("Meta", color = MgColors.TextSecondary)
                Text("${Formatters.integer(goals.calories)} kcal", style = MaterialTheme.typography.titleMedium, color = MgColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                if (remaining >= 0) {
                    Text("Restante", color = MgColors.TextSecondary)
                    Text("${Formatters.integer(remaining)} kcal", style = MaterialTheme.typography.titleMedium, color = MgColors.Primary)
                } else {
                    Text("Acima da meta", color = MgColors.TextSecondary)
                    Text("+${Formatters.integer(-remaining)} kcal", style = MaterialTheme.typography.titleMedium, color = MgColors.Error)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        MacroBar("Proteína", consumed.protein, goals.protein, MgColors.Protein)
        MacroBar("Carboidrato", consumed.carbs, goals.carbs, MgColors.Carbs)
        MacroBar("Gordura", consumed.fat, goals.fat, MgColors.Fat)
    }
}

@Composable
private fun MacroBar(label: String, consumed: Double, goal: Double, color: Color) {
    val passedGoal = consumed > goal
    val barColor = if (passedGoal) MgColors.Error else color
    val description = "$label: ${Formatters.integer(consumed)} de ${Formatters.integer(goal)} gramas" +
        if (passedGoal) ", acima da meta" else ""
    Column(
        Modifier
            .padding(vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Row {
            Text(label, color = MgColors.TextPrimary, modifier = Modifier.weight(1f))
            Text("${Formatters.integer(consumed)} / ${Formatters.integer(goal)} g", color = MgColors.TextSecondary)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { NutritionCalculator.percent(consumed, goal) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = MgColors.SurfaceHigh,
        )
    }
}

// ===================== 5. Água =====================

@Composable
private fun WaterCard(glasses: Int, isSaving: Boolean, onChange: (Int) -> Unit) {
    val goal = DiaryRepository.WATER_GOAL_GLASSES
    val ml = glasses * DiaryRepository.ML_PER_GLASS
    MgCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MgIcon(R.drawable.ic_water, null, tint = MgColors.Fat, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Água", style = MaterialTheme.typography.titleMedium, color = MgColors.TextPrimary)
                Text("$glasses de $goal copos • ${Formatters.integer(ml.toDouble())} ml", color = MgColors.TextSecondary)
            }
            FilledTonalIconButton(
                onClick = { onChange(-1) },
                enabled = glasses > 0 && !isSaving,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MgColors.SurfaceHigh),
            ) {
                MgIcon(R.drawable.ic_remove, "Remover um copo")
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = { onChange(+1) },
                enabled = !isSaving,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MgColors.Primary),
            ) {
                MgIcon(R.drawable.ic_add, "Adicionar um copo", tint = MgColors.OnPrimary)
            }
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { NutritionCalculator.percent(glasses.toDouble(), goal.toDouble()) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MgColors.Fat,
            trackColor = MgColors.SurfaceHigh,
        )
    }
}

// ===================== 6. Refeições =====================

@Composable
private fun MealCard(meal: MealSection, onAdd: () -> Unit, onRemove: (DiaryEntry) -> Unit) {
    MgCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(meal.mealType.emoji, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(meal.mealType.label, style = MaterialTheme.typography.titleMedium, color = MgColors.TextPrimary)
                Text("${Formatters.integer(meal.calories)} kcal", color = MgColors.TextSecondary)
            }
            FilledTonalIconButton(
                onClick = onAdd,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MgColors.PrimaryContainer),
            ) {
                MgIcon(R.drawable.ic_add, "Adicionar alimento no ${meal.mealType.label}", tint = MgColors.Primary)
            }
        }
        if (meal.entries.isEmpty()) {
            // Estado VAZIO da refeição
            Text(
                "Nada registrado ainda",
                color = MgColors.TextDisabled,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            Spacer(Modifier.height(8.dp))
            meal.entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(color = MgColors.Outline)
                EntryRow(entry, onRemove = { onRemove(entry) })
            }
        }
    }
}

@Composable
private fun EntryRow(entry: DiaryEntry, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.foodName, color = MgColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${Formatters.integer(entry.grams)} g • P ${Formatters.number(entry.macros.protein)} g • " +
                    "C ${Formatters.number(entry.macros.carbs)} g • G ${Formatters.number(entry.macros.fat)} g",
                color = MgColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text("${Formatters.integer(entry.macros.calories)} kcal", color = MgColors.TextPrimary, fontWeight = FontWeight.Bold)
        IconButton(onClick = onRemove) {
            MgIcon(R.drawable.ic_delete, "Remover ${entry.foodName}", tint = MgColors.TextSecondary)
        }
    }
}

// ===================== 7. Fechamento do dia =====================

@Composable
private fun ClosingCard(data: DiaryData, isSaving: Boolean, onFinish: () -> Unit) {
    // DayClosing? → null significa que o dia ainda não foi finalizado
    val closing = data.closing
    MgCard {
        SectionTitle("Fechamento do dia")
        Spacer(Modifier.height(8.dp))
        if (closing == null) {
            Text(
                if (data.selectedDate == data.today) {
                    "Quando terminar o dia, finalize para salvar o resumo de hoje."
                } else {
                    "Este dia ainda não foi finalizado."
                },
                color = MgColors.TextSecondary,
            )
        } else {
            val resultText = when (closing.result) {
                DayResult.ALL_GOALS_MET -> "🏆 Todas as metas batidas"
                DayResult.ALMOST_THERE -> "💪 Faltou só um pouco"
                DayResult.FAR_FROM_GOALS -> "Metas não alcançadas"
            }
            val time = closing.finishedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
            Text(
                "✅ Dia finalizado às $time • ${closing.goalsMet} de ${closing.totalGoals} metas",
                color = MgColors.TextPrimary,
            )
            Text(resultText, color = MgColors.Primary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = if (closing == null) "Finalizar o dia" else "Atualizar fechamento",
            onClick = onFinish,
            isLoading = isSaving,
            enabled = data.hasMealsOnSelectedDay || closing != null,
        )
        if (!data.hasMealsOnSelectedDay && closing == null) {
            Text(
                "Registre pelo menos uma refeição para finalizar.",
                color = MgColors.TextDisabled,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun DayResultDialog(
    evaluation: DayEvaluation,
    emoji: String,
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MgColors.Surface,
        icon = { Text(emoji, fontSize = 36.sp) },
        title = { Text(title, textAlign = TextAlign.Center) },
        text = {
            Column {
                Text(message, color = MgColors.TextSecondary)
                Spacer(Modifier.height(12.dp))
                for (check in evaluation.checks) {
                    // Ícone + texto + cor: o status não depende só da cor
                    val (statusText, color, icon) = when {
                        check.isMet -> Triple("Bateu", MgColors.Primary, R.drawable.ic_check_circle)
                        check.isNear -> Triple("Quase", MgColors.Carbs, R.drawable.ic_circle_outline)
                        else -> Triple("Faltou", MgColors.Error, R.drawable.ic_error_outline)
                    }
                    Row(
                        modifier = Modifier
                            .padding(vertical = 6.dp)
                            .clearAndSetSemantics { contentDescription = "${check.label}: ${check.detail}. $statusText" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MgIcon(icon, null, tint = color, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(check.label, color = MgColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text(check.detail, color = MgColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(statusText, color = color, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmText, color = MgColors.Primary, fontWeight = FontWeight.Bold) }
        },
        dismissButton = if (dismissText != null) {
            { TextButton(onClick = onDismiss) { Text(dismissText) } }
        } else {
            null
        },
    )
}

// ===================== 8. Treinos =====================

@Composable
private fun WorkoutCard(workout: Workout, isToday: Boolean, onClick: () -> Unit) {
    val description = "Treino ${workout.label}: ${workout.name}, ${workout.exercises.size} exercícios" +
        if (isToday) ", treino de hoje" else ""
    MgCard(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        borderColor = if (isToday) MgColors.Primary else MgColors.Outline,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = MgColors.PrimaryContainer, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(workout.label, color = MgColors.Primary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        workout.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MgColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isToday) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(50), color = MgColors.Primary) {
                            Text(
                                "HOJE",
                                color = MgColors.OnPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(workout.muscleGroup, color = MgColors.TextSecondary)
                Text(
                    if (workout.isEmpty) {
                        "Sem exercícios ainda"
                    } else {
                        "${workout.exercises.size} exercícios • ${workout.totalSets} séries • ~${workout.estimatedMinutes} min"
                    },
                    color = MgColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            MgIcon(R.drawable.ic_chevron_right, null, tint = MgColors.TextSecondary)
        }
    }
}

/** Janela "Novo treino". [onCreate] devolve o erro do nome (null = criado). */
@Composable
private fun NewWorkoutDialog(
    onCreate: (name: String, muscle: String) -> String?,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MgColors.Surface,
        title = { Text("Novo treino") },
        text = {
            Column {
                MgTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = "Nome do treino",
                    error = nameError,
                )
                MgTextField(
                    value = muscle,
                    onValueChange = { muscle = it },
                    label = "Grupo muscular (opcional)",
                    supportingText = "Ex.: Ombros, Core, Cardio",
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { nameError = onCreate(name, muscle) }) {
                Text("Criar", color = MgColors.Primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
