package md.slaider.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartRepository
import retrofit2.HttpException

enum class RegisterConflictField { EMAIL, PHONE }

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cartRepository: CartRepository,
) : ViewModel() {

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email

    private val _phone = MutableStateFlow("")
    val phone: StateFlow<String> = _phone

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password

    private val _confirmPassword = MutableStateFlow("")
    val confirmPassword: StateFlow<String> = _confirmPassword

    private val _agreedToTerms = MutableStateFlow(false)
    val agreedToTerms: StateFlow<Boolean> = _agreedToTerms

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _conflictField = MutableStateFlow<RegisterConflictField?>(null)
    val conflictField: StateFlow<RegisterConflictField?> = _conflictField

    private val _registerSucceeded = MutableSharedFlow<Unit>()
    val registerSucceeded: SharedFlow<Unit> = _registerSucceeded

    // Only true once the user has actually typed a confirmation — otherwise
    // this would flash red the instant they start typing the first password
    // field, before they've had any chance to confirm it.
    val passwordMismatch: StateFlow<Boolean> = combine(_password, _confirmPassword) { password, confirm ->
        confirm.isNotEmpty() && password != confirm
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val canSubmit: StateFlow<Boolean> = combine(
        combine(_name, _email, _phone) { name, email, phone -> Triple(name, email, phone) },
        combine(_password, _confirmPassword, _agreedToTerms) { password, confirm, agreed ->
            Triple(password, confirm, agreed)
        },
    ) { (name, email, phone), (password, confirm, agreed) ->
        name.isNotBlank() && email.isNotBlank() && phone.isNotBlank() &&
            password.isNotBlank() && password == confirm && agreed
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onNameChange(value: String) {
        _name.value = value
    }

    fun onEmailChange(value: String) {
        _email.value = value
        _errorMessage.value = null
        _conflictField.value = null
    }

    fun onPhoneChange(value: String) {
        _phone.value = value
        _errorMessage.value = null
        _conflictField.value = null
    }

    fun onPasswordChange(value: String) {
        _password.value = value
    }

    fun onConfirmPasswordChange(value: String) {
        _confirmPassword.value = value
    }

    fun onAgreedToTermsChange(value: Boolean) {
        _agreedToTerms.value = value
    }

    fun register() {
        viewModelScope.launch {
            _isLoading.value = true
            val localCart = cartRepository.snapshotLocalItems()
            authRepository.register(
                name = _name.value.trim(),
                email = _email.value.trim(),
                phone = _phone.value.trim(),
                password = _password.value,
            )
                .onSuccess {
                    cartRepository.mergeLocalIntoAccount(localCart)
                    _registerSucceeded.emit(Unit)
                }
                .onFailure { error ->
                    val (message, field) = errorDetailsFor(error)
                    _errorMessage.value = message
                    _conflictField.value = field
                }
            _isLoading.value = false
        }
    }

    private fun errorDetailsFor(error: Throwable): Pair<String, RegisterConflictField?> {
        if (error is HttpException && error.code() == 409) {
            val body = error.response()?.errorBody()?.string().orEmpty()
            return when {
                "Phone" in body -> "Этот номер телефона уже зарегистрирован" to RegisterConflictField.PHONE
                "Email" in body -> "Этот email уже зарегистрирован" to RegisterConflictField.EMAIL
                else -> "Этот email или номер телефона уже зарегистрирован" to null
            }
        }
        return "Не удалось зарегистрироваться — проверьте соединение и попробуйте снова" to null
    }
}
