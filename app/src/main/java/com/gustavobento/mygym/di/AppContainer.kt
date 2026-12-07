package com.gustavobento.mygym.di

import android.content.Context
import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.data.mock.DemoData
import com.gustavobento.mygym.data.repository.AuthRepository
import com.gustavobento.mygym.data.repository.DiaryRepository
import com.gustavobento.mygym.data.repository.FoodRepository
import com.gustavobento.mygym.data.repository.WorkoutRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Injeção de dependências MANUAL: cria uma única instância de cada repositório
 * e os ViewModels pegam daqui.
 */
class AppContainer(context: Context) {

    /** Escopo de corrotinas que vive enquanto o app estiver aberto. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val storage = LocalStorage(context.applicationContext)

    val authRepository = AuthRepository(storage)
    val foodRepository = FoodRepository(storage)
    val diaryRepository = DiaryRepository(storage)
    val workoutRepository = WorkoutRepository(storage)

    /**
     * Na primeira abertura, cria a conta demo EM SEGUNDO PLANO (gera hash da senha
     * e grava vários dias de exemplo). As telas esperam por isso com [awaitDemoData].
     */
    private val demoJob: Job = appScope.launch {
        // Se der erro, o app continua funcionando (só sem a conta de exemplo).
        // Nada é registrado em log para não expor dados da conta.
        runCatching {
            DemoData.createIfNeeded(storage, authRepository, diaryRepository, workoutRepository)
        }
    }

    suspend fun awaitDemoData() {
        demoJob.join()
    }
}
