package com.gustavobento.mygym.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Armazenamento local do app (arquivo privado do SharedPreferences).
 *
 * Os dados são objetos Kotlin convertidos para texto JSON com o
 * kotlinx.serialization:
 *  - [write] SERIALIZA (objeto → JSON) e salva;
 *  - [read] lê e DESSERIALIZA (JSON → objeto).
 *
 * Ler e gravar arquivo é trabalho de disco, então tudo roda fora da thread
 * principal ([ioDispatcher]), dentro de corrotinas (funções `suspend`).
 */
class LocalStorage(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /**
     * Lê a chave e desserializa. Retorna null quando a chave ainda não existe.
     * Se o JSON estiver corrompido, lança a exceção para a tela mostrar o estado de erro.
     */
    suspend fun <T> read(key: String, serializer: KSerializer<T>): T? = withContext(ioDispatcher) {
        val text: String? = prefs.getString(key, null)
        text?.let { json.decodeFromString(serializer, it) }
    }

    suspend fun <T> write(key: String, serializer: KSerializer<T>, value: T) = withContext(ioDispatcher) {
        val text = json.encodeToString(serializer, value)
        prefs.edit(commit = true) { putString(key, text) }
    }

    suspend fun readBoolean(key: String): Boolean = withContext(ioDispatcher) {
        prefs.getBoolean(key, false)
    }

    suspend fun saveBoolean(key: String, value: Boolean) = withContext(ioDispatcher) {
        prefs.edit(commit = true) { putBoolean(key, value) }
    }

    /** Leitura rápida e síncrona (só uma string): usada para saber a tela inicial. */
    fun readStringNow(key: String): String? = prefs.getString(key, null)

    suspend fun saveString(key: String, value: String) = withContext(ioDispatcher) {
        prefs.edit(commit = true) { putString(key, value) }
    }

    suspend fun remove(key: String) = withContext(ioDispatcher) {
        prefs.edit(commit = true) { remove(key) }
    }

    companion object {
        // "v2": a versão anterior (Parcial) salvava em outro formato de JSON.
        private const val FILE_NAME = "mygym_dados_v2"

        /** Configuração do JSON usada em todo o app. */
        val json = Json {
            ignoreUnknownKeys = true // campos novos/antigos não quebram a leitura
            encodeDefaults = true
        }
    }
}
