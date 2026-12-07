package com.gustavobento.mygym.data.repository

import com.gustavobento.mygym.data.local.LocalStorage
import com.gustavobento.mygym.model.Goal
import com.gustavobento.mygym.model.Sex
import com.gustavobento.mygym.model.User
import com.gustavobento.mygym.util.PasswordHasher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.util.UUID

/**
 * Cadastro, login e sessão do usuário.
 *
 * As contas são salvas como uma lista JSON (kotlinx.serialization). Para cada
 * conta guardamos os dados do usuário + salt + hash da senha (nunca a senha).
 *
 * Todas as operações são `suspend`: o hash da senha (PBKDF2) é um cálculo pesado
 * e roda em [Dispatchers.Default]; a leitura/gravação roda em IO (no LocalStorage).
 */
class AuthRepository(
    private val storage: LocalStorage,
    private val cpuDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /** Conta completa como é salva no JSON. O hash da senha não sai deste repositório. */
    @Serializable
    private data class StoredAccount(val user: User, val salt: String, val passwordHash: String)

    private val accountsSerializer = ListSerializer(StoredAccount.serializer())
    private val mutex = Mutex()

    suspend fun isEmailRegistered(email: String): Boolean {
        val cleanEmail = normalizeEmail(email)
        return loadAccounts().any { it.user.email == cleanEmail }
    }

    /**
     * Cria uma nova conta. Retorna null se o e-mail já estiver cadastrado.
     * @param startSession se true, o usuário já fica logado.
     */
    suspend fun register(
        name: String,
        email: String,
        password: String,
        sex: Sex,
        age: Int,
        weightKg: Double,
        heightCm: Double,
        goal: Goal,
        startSession: Boolean = true,
    ): User? = mutex.withLock {
        val cleanEmail = normalizeEmail(email)
        val accounts = loadAccounts()
        if (accounts.any { it.user.email == cleanEmail }) return@withLock null

        val user = User(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            email = cleanEmail,
            sex = sex,
            age = age,
            weightKg = weightKg,
            heightCm = heightCm,
            goal = goal,
        )
        val salt = PasswordHasher.generateSalt()
        val hash = withContext(cpuDispatcher) { PasswordHasher.hash(password, salt) }

        storage.write(KEY_ACCOUNTS, accountsSerializer, accounts + StoredAccount(user, salt, hash))
        if (startSession) storage.saveString(KEY_SESSION, user.id)
        user
    }

    /** Retorna o usuário se e-mail e senha estiverem corretos; senão, null. */
    suspend fun login(email: String, password: String): User? {
        val cleanEmail = normalizeEmail(email)
        val account = loadAccounts().find { it.user.email == cleanEmail } ?: return null

        val passwordOk = withContext(cpuDispatcher) {
            PasswordHasher.verify(password, account.salt, account.passwordHash)
        }
        if (!passwordOk) return null

        storage.saveString(KEY_SESSION, account.user.id)
        return account.user
    }

    /** Usuário logado no momento, ou null se ninguém estiver logado. */
    suspend fun currentUser(): User? {
        val userId = storage.readStringNow(KEY_SESSION) ?: return null
        return loadAccounts().find { it.user.id == userId }?.user
    }

    /** Leitura rápida (sem corrotina) só para decidir a primeira tela do app. */
    fun hasSession(): Boolean = storage.readStringNow(KEY_SESSION) != null

    suspend fun logout() {
        storage.remove(KEY_SESSION)
    }

    private fun normalizeEmail(email: String): String {
        return email.trim().lowercase()
    }

    private suspend fun loadAccounts(): List<StoredAccount> {
        return storage.read(KEY_ACCOUNTS, accountsSerializer) ?: emptyList()
    }

    companion object {
        private const val KEY_ACCOUNTS = "contas"
        private const val KEY_SESSION = "usuario_logado"
    }
}
