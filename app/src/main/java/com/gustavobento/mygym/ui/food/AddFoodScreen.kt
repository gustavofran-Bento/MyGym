package com.gustavobento.mygym.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.gustavobento.mygym.R
import com.gustavobento.mygym.model.Food
import com.gustavobento.mygym.model.MealType
import com.gustavobento.mygym.ui.components.EmptyState
import com.gustavobento.mygym.ui.components.ErrorState
import com.gustavobento.mygym.ui.components.LoadingState
import com.gustavobento.mygym.ui.components.MgIcon
import com.gustavobento.mygym.ui.components.MgTextField
import com.gustavobento.mygym.ui.components.PrimaryButton
import com.gustavobento.mygym.ui.state.UiState
import com.gustavobento.mygym.ui.state.appViewModel
import com.gustavobento.mygym.ui.theme.MgColors
import com.gustavobento.mygym.util.Formatters
import com.gustavobento.mygym.util.NutritionCalculator
import com.gustavobento.mygym.util.Validators
import java.time.LocalDate

/**
 * TELA 4 — Adicionar alimento a uma refeição.
 * 1. Busca e toca em um alimento (LazyColumn).
 * 2. Digita os gramas → proteína, carbo, gordura e kcal são calculados na hora.
 * 3. "Adicionar" salva no diário e volta para o Diário.
 */
@Composable
fun AddFoodScreen(
    date: LocalDate,
    mealType: MealType,
    onBack: () -> Unit,
    onAdded: (message: String) -> Unit,
    viewModel: AddFoodViewModel = appViewModel { AddFoodViewModel(it, date, mealType) },
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var showNewFood by rememberSaveable { mutableStateOf(false) }
    var inlineMessage by remember { mutableStateOf<String?>(null) }
    val currentOnAdded by rememberUpdatedState(onAdded)

    // A mensagem some sozinha depois de alguns segundos
    LaunchedEffect(inlineMessage) {
        if (inlineMessage != null) {
            delay(3_000)
            inlineMessage = null
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AddFoodEvent.Added -> currentOnAdded(event.message)
                is AddFoodEvent.Message -> inlineMessage = event.text
            }
        }
    }

    Scaffold(
        containerColor = MgColors.Background,
        topBar = {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 16.dp, top = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { MgIcon(R.drawable.ic_arrow_back, "Voltar") }
                    Column {
                        Text(
                            "${mealType.emoji} Adicionar ao ${mealType.label}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MgColors.TextPrimary,
                        )
                        Text(Formatters.relativeDate(date), color = MgColors.TextSecondary)
                    }
                }
                MgTextField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    label = "Buscar alimento",
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp),
                    leadingIcon = { MgIcon(R.drawable.ic_search, null, tint = MgColors.TextSecondary) },
                )
            }
        },
        bottomBar = {
            // Painel da porção: só aparece quando um alimento foi escolhido (FoodSelection?)
            selection?.let { current ->
                SelectionPanel(
                    selection = current,
                    mealLabel = mealType.label,
                    isSaving = isSaving,
                    message = inlineMessage,
                    onGramsChange = viewModel::onGramsChange,
                    onAdd = viewModel::addToDiary,
                    onClear = viewModel::clearSelection,
                )
            }
        },
    ) { padding ->
        // Feedback para cada estado da busca (operação assíncrona)
        when (val current = foods) {
            UiState.Loading -> LoadingState("Buscando alimentos…", Modifier.padding(padding))
            is UiState.Error -> ErrorState(
                message = current.message,
                modifier = Modifier.padding(padding),
                onAction = { viewModel.search() },
            )
            UiState.Empty -> EmptyState(
                emoji = "🔍",
                title = "Nenhum alimento encontrado",
                message = "Não achamos \"${query.trim()}\". Você pode cadastrá-lo.",
                modifier = Modifier.padding(padding),
                action = {
                    PrimaryButton(text = "Cadastrar novo alimento", onClick = { showNewFood = true })
                },
            )
            is UiState.Success -> FoodList(
                foods = current.data,
                selectedId = selection?.food?.id,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                onSelect = viewModel::selectFood,
                onNewFood = { showNewFood = true },
            )
        }
    }

    if (showNewFood) {
        NewFoodDialog(
            suggestedName = query.trim(),
            onSave = { name, protein, carbs, fat, portion ->
                val errors = viewModel.createFood(name, protein, carbs, fat, portion)
                if (!errors.hasError) showNewFood = false
                errors
            },
            onDismiss = { showNewFood = false },
        )
    }
}

@Composable
private fun FoodList(
    foods: List<Food>,
    selectedId: String?,
    contentPadding: PaddingValues,
    onSelect: (Food) -> Unit,
    onNewFood: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "new_food") {
            TextButton(onClick = onNewFood) {
                MgIcon(R.drawable.ic_add, null, tint = MgColors.Primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Não encontrou? Cadastrar novo alimento", color = MgColors.Primary, fontWeight = FontWeight.Bold)
            }
        }
        items(foods, key = { it.id }) { food ->
            FoodRow(food, isSelected = food.id == selectedId, onClick = { onSelect(food) })
            HorizontalDivider(color = MgColors.Outline)
        }
    }
}

@Composable
private fun FoodRow(food: Food, isSelected: Boolean, onClick: () -> Unit) {
    val per100g = food.per100g
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "${food.name}, ${Formatters.integer(per100g.calories)} quilocalorias em 100 gramas"
            }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    food.name,
                    color = if (isSelected) MgColors.Primary else MgColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (food.isCustom) {
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(50), color = MgColors.PrimaryContainer) {
                        Text(
                            "MEU",
                            color = MgColors.Primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Text(
                "${Formatters.integer(per100g.calories)} kcal • P ${Formatters.number(per100g.protein)} g • " +
                    "C ${Formatters.number(per100g.carbs)} g • G ${Formatters.number(per100g.fat)} g (100 g)",
                color = MgColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (isSelected) {
            MgIcon(R.drawable.ic_check_circle, null, tint = MgColors.Primary)
        }
    }
}

@Composable
private fun SelectionPanel(
    selection: FoodSelection,
    mealLabel: String,
    isSaving: Boolean,
    message: String?,
    onGramsChange: (String) -> Unit,
    onAdd: () -> Unit,
    onClear: () -> Unit,
) {
    val portion = selection.portion
    Surface(color = MgColors.Surface, shadowElevation = 8.dp) {
        Column(
            Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selection.food.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MgColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onClear) { Text("Trocar") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MgTextField(
                    value = selection.gramsText,
                    onValueChange = onGramsChange,
                    label = "Quantidade (g)",
                    error = selection.gramsError,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier.clearAndSetSemantics {
                        contentDescription = "Nesta porção: ${Formatters.integer(portion.calories)} quilocalorias, " +
                            "${Formatters.number(portion.protein)} gramas de proteína"
                    },
                ) {
                    Text("${Formatters.integer(portion.calories)} kcal", style = MaterialTheme.typography.titleLarge, color = MgColors.Primary)
                    Text(
                        "P ${Formatters.number(portion.protein)} g • C ${Formatters.number(portion.carbs)} g • G ${Formatters.number(portion.fat)} g",
                        color = MgColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            message?.let { Text(it, color = MgColors.TextSecondary, modifier = Modifier.padding(bottom = 8.dp)) }
            PrimaryButton(
                text = "Adicionar ao $mealLabel",
                onClick = onAdd,
                enabled = selection.grams != null,
                isLoading = isSaving,
            )
        }
    }
}

/** Janela "Novo alimento": as calorias são calculadas enquanto o usuário digita. */
@Composable
private fun NewFoodDialog(
    suggestedName: String,
    onSave: (name: String, protein: String, carbs: String, fat: String, portion: String) -> NewFoodErrors,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(suggestedName) }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var portion by rememberSaveable { mutableStateOf("100") }
    var errors by remember { mutableStateOf(NewFoodErrors()) }

    // Campo vazio ou inválido conta como 0 só para a prévia
    fun valueOf(text: String): Double = (Validators.parseNumber(text) ?: 0.0).coerceAtLeast(0.0)
    val calories = NutritionCalculator.caloriesFromMacros(valueOf(protein), valueOf(carbs), valueOf(fat))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MgColors.Surface,
        title = { Text("Novo alimento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                MgTextField(
                    value = name,
                    onValueChange = { name = it; errors = errors.copy(name = null) },
                    label = "Nome",
                    error = errors.name,
                )
                Text("Valores em 100 g", color = MgColors.TextSecondary, modifier = Modifier.padding(bottom = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MgTextField(
                        value = protein,
                        onValueChange = { protein = it; errors = errors.copy(protein = null) },
                        label = "Prot.",
                        error = errors.protein,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                    MgTextField(
                        value = carbs,
                        onValueChange = { carbs = it; errors = errors.copy(carbs = null) },
                        label = "Carbo",
                        error = errors.carbs,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                    MgTextField(
                        value = fat,
                        onValueChange = { fat = it; errors = errors.copy(fat = null) },
                        label = "Gord.",
                        error = errors.fat,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }
                MgTextField(
                    value = portion,
                    onValueChange = { portion = it; errors = errors.copy(portion = null) },
                    label = "Porção padrão (g)",
                    error = errors.portion,
                    keyboardType = KeyboardType.Decimal,
                )
                Text(
                    "${Formatters.integer(calories)} kcal em 100 g",
                    style = MaterialTheme.typography.titleMedium,
                    color = MgColors.Primary,
                )
                Text(
                    "${Formatters.number(valueOf(protein))} × 4 + ${Formatters.number(valueOf(carbs))} × 4 + " +
                        "${Formatters.number(valueOf(fat))} × 9",
                    color = MgColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { errors = onSave(name, protein, carbs, fat, portion) }) {
                Text("Salvar", color = MgColors.Primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
