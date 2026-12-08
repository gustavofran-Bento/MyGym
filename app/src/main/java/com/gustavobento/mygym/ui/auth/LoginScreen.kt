package com.gustavobento.mygym.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gustavobento.mygym.R
import com.gustavobento.mygym.model.Goal
import com.gustavobento.mygym.model.Sex
import com.gustavobento.mygym.ui.components.MgCard
import com.gustavobento.mygym.ui.components.MgIcon
import com.gustavobento.mygym.ui.components.MgTextField
import com.gustavobento.mygym.ui.components.PrimaryButton
import com.gustavobento.mygym.ui.state.appViewModel
import com.gustavobento.mygym.ui.theme.MgColors
import com.gustavobento.mygym.util.Formatters
import com.gustavobento.mygym.util.Validators

/**
 * TELA 1 — Login e cadastro na mesma tela.
 * O seletor "Entrar / Criar conta" mostra ou esconde os campos do cadastro.
 */
@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    viewModel: LoginViewModel = appViewModel { LoginViewModel(it) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnLoggedIn by rememberUpdatedState(onLoggedIn)

    // Sucesso: avisa a navegação (uma vez) para abrir o Diário
    LaunchedEffect(state.loggedIn) {
        if (state.loggedIn) currentOnLoggedIn()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MgColors.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Header(isRegisterMode = state.isRegisterMode)
            Spacer(Modifier.height(24.dp))

            ChoiceRow(
                options = listOf(false to "Entrar", true to "Criar conta"),
                selected = state.isRegisterMode,
                onSelect = viewModel::onModeChange,
            )
            Spacer(Modifier.height(20.dp))

            AnimatedVisibility(visible = state.isRegisterMode) {
                MgTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = "Nome",
                    error = state.nameError,
                    leadingIcon = { MgIcon(R.drawable.ic_person_field, null, tint = MgColors.TextSecondary) },
                )
            }
            MgTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "E-mail",
                error = state.emailError,
                keyboardType = KeyboardType.Email,
                leadingIcon = { MgIcon(R.drawable.ic_email, null, tint = MgColors.TextSecondary) },
            )
            MgTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = "Senha",
                error = state.passwordError,
                supportingText = if (state.isRegisterMode) "Mínimo de ${Validators.MIN_PASSWORD_LENGTH} caracteres" else null,
                keyboardType = KeyboardType.Password,
                visualTransformation = PasswordVisualTransformation(),
                leadingIcon = { MgIcon(R.drawable.ic_lock, null, tint = MgColors.TextSecondary) },
            )

            AnimatedVisibility(visible = state.isRegisterMode) {
                RegisterFields(state = state, viewModel = viewModel)
            }

            // Erro geral da operação assíncrona (ex.: falha ao salvar)
            state.generalError?.let { message ->
                Text(
                    text = message,
                    color = MgColors.Error,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = if (state.isRegisterMode) "CRIAR CONTA" else "ENTRAR",
                onClick = viewModel::submit,
                isLoading = state.isSubmitting,
            )

            if (!state.isRegisterMode) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = viewModel::fillDemoAccount,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    enabled = !state.isSubmitting,
                ) {
                    Text("Preencher com a conta demo", color = MgColors.Primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Header(isRegisterMode: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Surface(shape = CircleShape, color = MgColors.PrimaryContainer, modifier = Modifier.size(72.dp)) {
            MgIcon(
                icon = R.drawable.ic_dumbbell,
                contentDescription = null,
                tint = MgColors.Primary,
                modifier = Modifier.padding(18.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (isRegisterMode) "Crie sua conta" else "Bem-vindo ao MyGym",
            style = MaterialTheme.typography.headlineMedium,
            color = MgColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isRegisterMode) {
                "Com seus dados calculamos sua meta diária de calorias e macros"
            } else {
                "Treino e alimentação no mesmo lugar"
            },
            color = MgColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RegisterFields(state: LoginUiState, viewModel: LoginViewModel) {
    Column {
        MgTextField(
            value = state.passwordConfirm,
            onValueChange = viewModel::onPasswordConfirmChange,
            label = "Confirmar senha",
            error = state.passwordConfirmError,
            keyboardType = KeyboardType.Password,
            visualTransformation = PasswordVisualTransformation(),
            leadingIcon = { MgIcon(R.drawable.ic_lock, null, tint = MgColors.TextSecondary) },
        )

        Text("Sexo", color = MgColors.TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        ChoiceRow(
            options = Sex.entries.map { it to it.label },
            selected = state.sex,
            onSelect = viewModel::onSexChange,
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MgTextField(
                value = state.age,
                onValueChange = viewModel::onAgeChange,
                label = "Idade",
                error = state.ageError,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
            MgTextField(
                value = state.weight,
                onValueChange = viewModel::onWeightChange,
                label = "Peso (kg)",
                error = state.weightError,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            MgTextField(
                value = state.height,
                onValueChange = viewModel::onHeightChange,
                label = "Altura (cm)",
                error = state.heightError,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
        }

        Text("Objetivo", color = MgColors.TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        ChoiceRow(
            options = Goal.entries.map { it to it.label },
            selected = state.goal,
            onSelect = viewModel::onGoalChange,
        )
        Spacer(Modifier.height(16.dp))

        // Prévia da meta: atualiza a cada mudança em idade, peso, altura, sexo ou objetivo
        MgCard(borderColor = MgColors.PrimaryContainer) {
            Text("SUA META DIÁRIA", color = MgColors.TextSecondary, style = MaterialTheme.typography.labelLarge)
            val preview = state.goalPreview
            if (preview == null) {
                Text("— kcal", style = MaterialTheme.typography.headlineMedium, color = MgColors.Primary)
                Text("Preencha idade, peso e altura para ver sua meta", color = MgColors.TextSecondary)
            } else {
                Text(
                    "${Formatters.integer(preview.calories)} kcal",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MgColors.Primary,
                )
                Text(
                    "Proteína ${Formatters.integer(preview.protein)} g • Carbo ${Formatters.integer(preview.carbs)} g • " +
                        "Gordura ${Formatters.integer(preview.fat)} g",
                    color = MgColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Grupo de opções lado a lado (só uma marcada). Usado em modo, sexo e objetivo. */
@Composable
fun <T> ChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((value, label) in options) {
            val isSelected = value == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(value) }),
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) MgColors.Primary else MgColors.Surface,
                border = BorderStroke(1.dp, if (isSelected) MgColors.Primary else MgColors.Outline),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) MgColors.OnPrimary else MgColors.TextPrimary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
