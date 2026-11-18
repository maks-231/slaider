package md.slaider.app.data.auth

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import md.slaider.app.data.model.User
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.LoginRequestDto
import md.slaider.app.data.remote.dto.ProfileUpdateRequestDto
import md.slaider.app.data.remote.dto.RegisterRequestDto

@Singleton
class AuthRepository @Inject constructor(
    private val api: SlaiderApi,
    private val tokenStore: TokenStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    init {
        scope.launch { restoreSession() }
    }

    private suspend fun restoreSession() {
        val token = tokenStore.tokenFlow.first()
        if (token == null) {
            _currentUser.value = null
            return
        }
        // Token might be expired/invalid server-side — getMe() 401ing is how we find out.
        runCatching { api.getMe() }
            .onSuccess { _currentUser.value = it.toDomain() }
            .onFailure {
                tokenStore.clearToken()
                _currentUser.value = null
            }
    }

    suspend fun register(name: String, email: String, phone: String, password: String): Result<Unit> =
        runCatching {
            val token = api.register(RegisterRequestDto(name, email, phone, password))
            tokenStore.saveToken(token.accessToken)
            _currentUser.value = api.getMe().toDomain()
        }

    suspend fun login(email: String, password: String): Result<Unit> =
        runCatching {
            val token = api.login(LoginRequestDto(email, password))
            tokenStore.saveToken(token.accessToken)
            _currentUser.value = api.getMe().toDomain()
        }

    suspend fun logout() {
        tokenStore.clearToken()
        _currentUser.value = null
    }

    suspend fun updateProfile(name: String, phone: String): Result<Unit> =
        runCatching {
            _currentUser.value = api.updateProfile(ProfileUpdateRequestDto(name, phone)).toDomain()
        }

    suspend fun deactivateAccount(): Result<Unit> =
        runCatching { api.deactivateAccount() }
            .onSuccess {
                // Mirrors logout() — the backend token is dead now too (soft-deleted
                // users are rejected by get_current_user), nothing left to keep locally.
                tokenStore.clearToken()
                _currentUser.value = null
            }
}
