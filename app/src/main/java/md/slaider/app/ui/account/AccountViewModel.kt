package md.slaider.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.model.User

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    val currentUser: StateFlow<User?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _isEditing = MutableStateFlow(false)
    val isEditing: StateFlow<Boolean> = _isEditing

    private val _editName = MutableStateFlow("")
    val editName: StateFlow<String> = _editName

    private val _editPhone = MutableStateFlow("")
    val editPhone: StateFlow<String> = _editPhone

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    fun startEditing() {
        val user = currentUser.value ?: return
        _editName.value = user.name
        _editPhone.value = user.phone
        _isEditing.value = true
    }

    fun cancelEditing() {
        _isEditing.value = false
    }

    fun onEditNameChange(value: String) {
        _editName.value = value
    }

    fun onEditPhoneChange(value: String) {
        _editPhone.value = value
    }

    fun saveProfile() {
        viewModelScope.launch {
            _isSaving.value = true
            authRepository.updateProfile(_editName.value.trim(), _editPhone.value.trim())
                .onSuccess { _isEditing.value = false }
            _isSaving.value = false
        }
    }

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }
}
