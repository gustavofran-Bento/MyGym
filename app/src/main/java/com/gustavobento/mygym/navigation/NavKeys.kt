package com.gustavobento.mygym.navigation

import androidx.navigation3.runtime.NavKey
import com.gustavobento.mygym.model.MealType
import kotlinx.serialization.Serializable

/*
 * Destinos (telas) do app no Navigation 3.
 *
 * Cada tela é uma "chave" (NavKey). A pilha de navegação (back stack) é só uma
 * lista dessas chaves: abrir uma tela = adicionar a chave; voltar = remover a última.
 *
 * As chaves são @Serializable: o Navigation 3 usa o kotlinx.serialization para
 * salvar a pilha e restaurá-la quando a tela gira ou o sistema fecha o app.
 */

/** TELA 1 — Login e cadastro. */
@Serializable
data object LoginKey : NavKey

/** TELA 2 — Diário (tela principal). */
@Serializable
data object DiaryKey : NavKey

/** TELA 3 — Detalhe de um treino. Leva o id e o nome do treino como argumentos. */
@Serializable
data class WorkoutDetailKey(val workoutId: Int, val workoutName: String) : NavKey

/** TELA 4 — Adicionar alimento a uma refeição de um dia (data em epochDay). */
@Serializable
data class AddFoodKey(val dateEpochDay: Long, val mealType: MealType) : NavKey
