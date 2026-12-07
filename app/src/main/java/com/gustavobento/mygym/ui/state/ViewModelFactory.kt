package com.gustavobento.mygym.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gustavobento.mygym.appContainer
import com.gustavobento.mygym.di.AppContainer

/**
 * Pega (ou cria, na primeira vez) o ViewModel da tela atual, entregando a ele
 * os repositórios do [AppContainer].
 *
 * Com o Navigation 3, cada tela da pilha tem o próprio "dono" de ViewModels
 * (rememberViewModelStoreNavEntryDecorator). Por isso o container é buscado
 * pelo Context do Compose, e não pelos "extras" da criação do ViewModel.
 *
 * Uso: `val vm = appViewModel { container -> MeuViewModel(container) }`
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(noinline create: (AppContainer) -> VM): VM {
    val container = LocalContext.current.appContainer
    return viewModel { create(container) }
}
