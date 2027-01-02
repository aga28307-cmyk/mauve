package com.example.kinopoisk.data.auth

import androidx.compose.runtime.Immutable
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

@Immutable
data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val isEmailVerified: Boolean = false
) {
    val effectiveName: String
        get() = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "Пользователь" } }

    val initials: String
        get() = effectiveName
            .split(Regex("[\\s._-]+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "M" }
}

interface AuthService {
    val currentUser: StateFlow<AuthUser?>
    suspend fun register(email: String, password: String, displayName: String): Result<AuthUser>
    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser>
    suspend fun signOut(): Result<Unit>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun updateDisplayName(displayName: String): Result<AuthUser>
}

class FirebaseAuthService : AuthService {

    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    private val _currentUser = MutableStateFlow(auth?.currentUser?.toAuthUser())
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val latest = firebaseAuth.currentUser?.toAuthUser()
        val prev = _currentUser.value
        // Preserve freshly entered displayName if AuthStateListener fires before profile reload completes
        _currentUser.value = if (latest != null && prev != null && latest.uid == prev.uid &&
            latest.displayName.isBlank() && prev.displayName.isNotBlank()
        ) {
            latest.copy(displayName = prev.displayName)
        } else {
            latest
        }
    }

    init {
        auth?.addAuthStateListener(authStateListener)
    }

    private suspend fun <T> runAuthCatching(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(mapAuthException(e))
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        displayName: String
    ): Result<AuthUser> {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().take(80)
        val validationError = validateCredentials(cleanEmail, password, requireStrongPassword = true)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

        val firebaseAuth = auth
            ?: return Result.failure(IllegalStateException("Firebase Auth не инициализирован."))

        return runAuthCatching {
            val result = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val firebaseUser = result.user
                ?: throw IllegalStateException("Не удалось получить данные созданного аккаунта.")

            if (cleanName.isNotBlank()) {
                try {
                    val profileReq = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    firebaseUser.updateProfile(profileReq).await()
                    firebaseUser.reload().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Non-fatal: local AuthUser still keeps cleanName and Firestore profile syncs it
                }
            }

            val mapped = firebaseUser.toAuthUser(overrideDisplayName = cleanName.ifBlank { null })
            _currentUser.value = mapped
            mapped
        }
    }

    override suspend fun signIn(email: String, password: String): Result<AuthUser> {
        val cleanEmail = email.trim()
        val validationError = validateCredentials(cleanEmail, password, requireStrongPassword = false)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

        val firebaseAuth = auth
            ?: return Result.failure(IllegalStateException("Firebase Auth не инициализирован."))

        return runAuthCatching {
            val result = firebaseAuth.signInWithEmailAndPassword(cleanEmail, password).await()
            val firebaseUser = result.user
                ?: throw IllegalStateException("Не удалось выполнить вход.")
            val mapped = firebaseUser.toAuthUser()
            _currentUser.value = mapped
            mapped
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
        val cleanToken = idToken.trim()
        if (cleanToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Пустой токен Google."))
        }
        val firebaseAuth = auth
            ?: return Result.failure(IllegalStateException("Firebase Auth не инициализирован."))

        return runAuthCatching {
            val credential = GoogleAuthProvider.getCredential(cleanToken, null)
            val result = firebaseAuth.signInWithCredential(credential).await()
            val firebaseUser = result.user
                ?: throw IllegalStateException("Не удалось получить данные Google-аккаунта.")
            val mapped = firebaseUser.toAuthUser()
            _currentUser.value = mapped
            mapped
        }
    }

    override suspend fun signOut(): Result<Unit> {
        return try {
            auth?.signOut()
            _currentUser.value = null
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(mapAuthException(e))
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (!isValidEmailFormat(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Введите корректный адрес электронной почты."))
        }
        val firebaseAuth = auth
            ?: return Result.failure(IllegalStateException("Firebase Auth не инициализирован."))

        return runAuthCatching {
            firebaseAuth.sendPasswordResetEmail(cleanEmail).await()
        }
    }

    override suspend fun updateDisplayName(displayName: String): Result<AuthUser> {
        val cleanName = displayName.trim().take(80)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Имя не может быть пустым."))
        }
        val firebaseUser = auth?.currentUser
            ?: return Result.failure(IllegalStateException("Сначала войдите в аккаунт."))

        return runAuthCatching {
            val profileReq = UserProfileChangeRequest.Builder()
                .setDisplayName(cleanName)
                .build()
            firebaseUser.updateProfile(profileReq).await()
            try {
                firebaseUser.reload().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Keep updated name locally
            }
            val updated = firebaseUser.toAuthUser(overrideDisplayName = cleanName)
            _currentUser.value = updated
            updated
        }
    }

    private fun FirebaseUser.toAuthUser(overrideDisplayName: String? = null): AuthUser {
        return AuthUser(
            uid = uid,
            email = email.orEmpty(),
            displayName = overrideDisplayName ?: displayName.orEmpty(),
            isEmailVerified = isEmailVerified
        )
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")

        fun isValidEmailFormat(email: String): Boolean =
            email.length in 3..254 && EMAIL_REGEX.matches(email)

        fun validateCredentials(
            email: String,
            password: String,
            requireStrongPassword: Boolean
        ): String? {
            if (!isValidEmailFormat(email)) {
                return "Введите корректный адрес электронной почты."
            }
            if (password.isBlank()) {
                return "Введите пароль."
            }
            if (requireStrongPassword && password.length < 6) {
                return "Пароль должен содержать минимум 6 символов."
            }
            return null
        }

        fun mapAuthException(error: Throwable): IllegalStateException {
            val message = when (error) {
                is FirebaseAuthWeakPasswordException ->
                    "Слишком простой пароль. Используйте минимум 6 символов."
                is FirebaseAuthUserCollisionException ->
                    "Аккаунт с таким email уже зарегистрирован."
                is FirebaseAuthInvalidUserException ->
                    "Аккаунт с таким email не найден."
                is FirebaseAuthInvalidCredentialsException ->
                    "Неверный email или пароль."
                is FirebaseNetworkException ->
                    "Нет подключения к интернету. Проверьте сеть и попробуйте снова."
                is FirebaseAuthException -> when (error.errorCode) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        "Вход по Email/Password ещё не включён в Firebase Console (Authentication → Sign-in method)."
                    "ERROR_TOO_MANY_REQUESTS" ->
                        "Слишком много попыток. Подождите немного и попробуйте снова."
                    else -> {
                        val raw = error.localizedMessage.orEmpty()
                        if (raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true)) {
                            "Сервис Authentication ещё не активирован в Firebase Console (mauve-2facb → Build → Authentication → Get started → Email/Password)."
                        } else {
                            raw.ifBlank { "Ошибка авторизации Firebase (${error.errorCode})." }
                        }
                    }
                }
                else -> {
                    val raw = error.localizedMessage.orEmpty()
                    if (raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true)) {
                        "Сервис Authentication ещё не активирован в Firebase Console (mauve-2facb → Build → Authentication → Get started → Email/Password)."
                    } else {
                        raw.ifBlank { "Не удалось выполнить операцию авторизации." }
                    }
                }
            }
            return IllegalStateException(message, error)
        }
    }
}
