package com.gustavobento.mygym.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Mostra mensagens rápidas (Snackbar) na parte de baixo da tela.
 * Fica no nível do app para a mensagem continuar visível depois de trocar de tela
 * (ex.: "Treino concluído!" aparece já de volta no Diário).
 */
@Stable
class AppMessenger(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope,
) {
    fun show(message: String) {
        scope.launch {
            hostState.currentSnackbarData?.dismiss()
            hostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    /** Mensagem com um botão (ex.: "Desfazer"). [onAction] roda só se o botão for tocado. */
    fun showWithAction(message: String, actionLabel: String, onAction: () -> Unit) {
        scope.launch {
            hostState.currentSnackbarData?.dismiss()
            val result = hostState.showSnackbar(message, actionLabel = actionLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}
