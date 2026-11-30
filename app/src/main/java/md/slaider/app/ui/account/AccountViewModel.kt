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
import md.slaider.app.data.catalog.CatalogRepository
import md.slaider.app.data.model.User
import md.slaider.app.data.settings.AppLanguage
import md.slaider.app.data.settings.LanguageStore
import md.slaider.app.ui.strings.UiError

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val languageStore: LanguageStore,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    val currentUser: StateFlow<User?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val language: StateFlow<AppLanguage> = languageStore.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.RU)

    private val _isEditing = MutableStateFlow(false)
    val isEditing: StateFlow<Boolean> = _isEditing

    private val _editName = MutableStateFlow("")
    val editName: StateFlow<String> = _editName

    private val _editPhone = MutableStateFlow("")
    val editPhone: StateFlow<String> = _editPhone

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    private val _showDeleteAccountConfirm = MutableStateFlow(false)
    val showDeleteAccountConfirm: StateFlow<Boolean> = _showDeleteAccountConfirm

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount

    private val _deleteAccountError = MutableStateFlow<UiError?>(null)
    val deleteAccountError: StateFlow<UiError?> = _deleteAccountError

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

    fun setLanguage(newLanguage: AppLanguage) {
        viewModelScope.launch {
            languageStore.saveLanguage(newLanguage)
            catalogRepository.refetchAllCached()
        }
    }

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }

    fun onDeleteAccountClick() {
        _deleteAccountError.value = null
        _showDeleteAccountConfirm.value = true
    }

    fun dismissDeleteAccountConfirm() {
        _showDeleteAccountConfirm.value = false
    }

    fun confirmDeleteAccount() {
        viewModelScope.launch {
            _isDeletingAccount.value = true
            authRepository.deactivateAccount()
                .onSuccess { _showDeleteAccountConfirm.value = false }
                .onFailure {
                    _deleteAccountError.value = UiError.ACCOUNT_DELETE_FAILED
                }
            _isDeletingAccount.value = false
        }
    }
}
