package com.gustavobento.mygym.ui.state

/**
 * Estados possíveis de uma operação assíncrona mostrada na tela.
 * Cada tela usa um `when` sobre este tipo para dar o feedback certo:
 * - [Loading]: carregando (indicador de progresso);
 * - [Empty]: deu certo, mas não há nada para mostrar (mensagem de lista vazia);
 * - [Success]: deu certo e há dados;
 * - [Error]: falhou (mensagem + botão de tentar de novo).
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
