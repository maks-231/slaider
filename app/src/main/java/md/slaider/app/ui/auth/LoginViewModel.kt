package md.slaider.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.ui.strings.UiError

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cartRepository: CartRepository,
) : ViewModel() {

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _errorMessage = MutableStateFlow<UiError?>(null)
    val errorMessage: StateFlow<UiError?> = _errorMessage

    private val _loginSucceeded = MutableSharedFlow<Unit>()
    val loginSucceeded: SharedFlow<Unit> = _loginSucceeded

    val canSubmit: StateFlow<Boolean> = combine(_email, _password) { email, password ->
        email.isNotBlank() && password.isNotBlank()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onEmailChange(value: String) {
        _email.value = value
        _errorMessage.value = null
    }

    fun onPasswordChange(value: String) {
        _password.value = value
        _errorMessage.value = null
    }

    fun login() {
        viewModelScope.launch {
            _isLoading.value = true
            // Snapshot before touching auth state — the reactive cart refresh
            // in CartRepository's init fires as soon as currentUser flips
            // non-null, which would otherwise race the merge for the local
            // guest cart it's supposed to read from.
            val localCart = cartRepository.snapshotLocalItems()
            authRepository.login(_email.value.trim(), _password.value)
                .onSuccess {
                    cartRepository.mergeLocalIntoAccount(localCart)
                    _loginSucceeded.emit(Unit)
                }
                .onFailure { _errorMessage.value = UiError.INVALID_CREDENTIALS }
            _isLoading.value = false
        }
    }
}
