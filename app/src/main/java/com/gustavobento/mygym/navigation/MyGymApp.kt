package com.gustavobento.mygym.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.gustavobento.mygym.ui.auth.LoginScreen
import com.gustavobento.mygym.ui.components.AppMessenger
import com.gustavobento.mygym.ui.diary.DiaryScreen
import com.gustavobento.mygym.ui.food.AddFoodScreen
import com.gustavobento.mygym.ui.theme.MgColors
import com.gustavobento.mygym.ui.workout.WorkoutDetailScreen
import java.time.LocalDate

/**
 * Raiz do app: a pilha de navegação (Navigation 3) e o NavDisplay,
 * que mostra a tela do topo da pilha. Tudo dentro de uma única Activity.
 */
@Composable
fun MyGymApp(startKey: NavKey) {
    // A pilha começa com a tela inicial e é salva automaticamente (rotação/processo)
    val backStack = rememberNavBackStack(startKey)

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val messenger = remember(snackbarHostState, scope) { AppMessenger(snackbarHostState, scope) }

    /** Troca a pilha inteira por uma tela (login ↔ diário): "voltar" não retorna à anterior. */
    fun resetTo(key: NavKey) {
        backStack.add(key)
        while (backStack.size > 1) backStack.removeAt(0)
    }

    fun goBack() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    Box(Modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            onBack = { goBack() },
            entryDecorators = listOf(
                // Guarda o estado do rememberSaveable de cada tela
                rememberSaveableStateHolderNavEntryDecorator(),
                // Cada tela da pilha ganha os próprios ViewModels (limpos ao sair da pilha)
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<LoginKey> {
                    LoginScreen(onLoggedIn = { resetTo(DiaryKey) })
                }
                entry<DiaryKey> {
                    DiaryScreen(
                        messenger = messenger,
                        onOpenWorkout = { workout ->
                            backStack.add(WorkoutDetailKey(workout.id, workout.name))
                        },
                        onAddFood = { date, mealType ->
                            backStack.add(AddFoodKey(date.toEpochDay(), mealType))
                        },
                        onLoggedOut = { resetTo(LoginKey) },
                    )
                }
                entry<WorkoutDetailKey> { key ->
                    WorkoutDetailScreen(
                        workoutId = key.workoutId,
                        workoutName = key.workoutName,
                        onBack = { goBack() },
                        onFinished = { message ->
                            goBack()
                            messenger.show(message)
                        },
                    )
                }
                entry<AddFoodKey> { key ->
                    AddFoodScreen(
                        date = LocalDate.ofEpochDay(key.dateEpochDay),
                        mealType = key.mealType,
                        onBack = { goBack() },
                        onAdded = { message ->
                            goBack()
                            messenger.show(message)
                        },
                    )
                }
            },
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(12.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = MgColors.SurfaceHigh,
                contentColor = MgColors.TextPrimary,
                actionColor = MgColors.Primary,
            )
        }
    }
}
