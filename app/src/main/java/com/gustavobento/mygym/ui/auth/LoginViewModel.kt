package com.gustavobento.mygym.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gustavobento.mygym.data.mock.DemoData
import com.gustavobento.mygym.di.AppContainer
import com.gustavobento.mygym.model.Goal
import com.gustavobento.mygym.model.Macros
import com.gustavobento.mygym.model.Sex
import com.gustavobento.mygym.util.NutritionCalculator
import com.gustavobento.mygym.util.Validators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado da tela de Login/Cadastro.
 * Os erros são `String?`: null quando o campo está válido.
 */
data class LoginUiState(
    val isRegisterMode: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val age: String = "",
    val weight: String = "",
    val height: String = "",
    val sex: Sex = Sex.MALE,
    val goal: Goal = Goal.MAINTAIN,
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val passwordConfirmError: String? = null,
    val ageError: String? = null,
    val weightError: String? = null,
    val heightError: String? = null,
    /** Erro geral da operação (ex.: falha ao salvar). */
    val generalError: String? = null,
    /** true enquanto a corrotina de login/cadastro está rodando. */
    val isSubmitting: Boolean = false,
    val loggedIn: Boolean = false,
) {
    /** Meta diária calculada na hora; null enquanto idade/peso/altura não forem válidos. */
    val goalPreview: Macros?
        get() {
            val ageValue: Double? = Validators.parseNumber(age)
            val weightValue: Double? = Validators.parseNumber(weight)
            val heightValue: Double? = Validators.parseNumber(height)
            val allValid = Validators.validateAge(age) == null &&
                Validators.validateWeight(weight) == null &&
                Validators.validateHeight(height) == null
            if (!allValid || ageValue == null || weightValue == null || heightValue == null) return null
            return NutritionCalculator.dailyGoals(sex, ageValue.toInt(), weightValue, heightValue, goal)
        }

    /** Nunca exibe as senhas se este objeto for impresso (ex.: em um log). */
    override fun toString(): String {
        return "LoginUiState(isRegisterMode=$isRegisterMode, isSubmitting=$isSubmitting, loggedIn=$loggedIn)"
    }
}

class LoginViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    // ---------- Ações do usuário ----------

    fun onModeChange(register: Boolean) = _state.update {
        it.copy(
            isRegisterMode = register,
            emailError = null,
            passwordError = null,
            generalError = null,
        )
    }

    fun onNameChange(value: String) = _state.update { it.copy(name = value, nameError = null) }
    fun onEmailChange(value: String) = _state.update { it.copy(email = value, emailError = null, generalError = null) }
    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, passwordError = null, generalError = null) }
    fun onPasswordConfirmChange(value: String) = _state.update { it.copy(passwordConfirm = value, passwordConfirmError = null) }
    fun onAgeChange(value: String) = _state.update { it.copy(age = value, ageError = null) }
    fun onWeightChange(value: String) = _state.update { it.copy(weight = value, weightError = null) }
    fun onHeightChange(value: String) = _state.update { it.copy(height = value, heightError = null) }
    fun onSexChange(value: Sex) = _state.update { it.copy(sex = value) }
    fun onGoalChange(value: Goal) = _state.update { it.copy(goal = value) }

    fun fillDemoAccount() = _state.update {
        it.copy(
            isRegisterMode = false,
            email = DemoData.DEMO_EMAIL,
            password = DemoData.DEMO_PASSWORD,
            emailError = null,
            passwordError = null,
            generalError = null,
        )
    }

    fun submit() {
        if (_state.value.isSubmitting) return
        if (_state.value.isRegisterMode) register() else login()
    }

    // ---------- Entrar ----------

    private fun login() {
        val current = _state.value
        val emailError = Validators.validateEmail(current.email)
        val passwordError = Validators.validatePassword(current.password)
        _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
        if (emailError != null || passwordError != null) return

        runOperation {
            // A conta demo é criada em segundo plano na primeira abertura
            container.awaitDemoData()
            val user = container.authRepository.login(current.email, current.password)
            if (user == null) {
                _state.update { it.copy(isSubmitting = false, passwordError = "E-mail ou senha incorretos") }
            } else {
                _state.update { it.copy(isSubmitting = false, loggedIn = true) }
            }
        }
    }

    // ---------- Criar conta ----------

    private fun register() {
        val s = _state.value
        val updated = s.copy(
            nameError = Validators.validateName(s.name),
            emailError = Validators.validateEmail(s.email),
            passwordError = Validators.validatePassword(s.password),
            passwordConfirmError = Validators.validatePasswordConfirmation(s.password, s.passwordConfirm),
            ageError = Validators.validateAge(s.age),
            weightError = Validators.validateWeight(s.weight),
            heightError = Validators.validateHeight(s.height),
        )
        _state.value = updated
        val hasError = listOf(
            updated.nameError, updated.emailError, updated.passwordError, updated.passwordConfirmError,
            updated.ageError, updated.weightError, updated.heightError,
        ).any { it != null }
        if (hasError) return

        runOperation {
            container.awaitDemoData()
            val user = container.authRepository.register(
                name = s.name,
                email = s.email,
                password = s.password,
                sex = s.sex,
                age = Validators.toNumber(s.age).toInt(),
                weightKg = Validators.toNumber(s.weight),
                heightCm = Validators.toNumber(s.height),
                goal = s.goal,
            )
            if (user == null) {
                _state.update { it.copy(isSubmitting = false, emailError = "Este e-mail já está cadastrado") }
            } else {
                _state.update { it.copy(isSubmitting = false, loggedIn = true) }
            }
        }
    }

    /** Roda a operação em uma corrotina, mostrando "carregando" e tratando falhas. */
    private fun runOperation(block: suspend () -> Unit) {
        _state.update { it.copy(isSubmitting = true, generalError = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mensagem genérica: nenhum dado digitado (e-mail/senha) vai para a tela ou para logs
                _state.update {
                    it.copy(isSubmitting = false, generalError = "Não foi possível concluir. Tente novamente.")
                }
            }
        }
    }
}
