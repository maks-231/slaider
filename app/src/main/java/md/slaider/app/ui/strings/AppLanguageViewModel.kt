package md.slaider.app.ui.strings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import md.slaider.app.data.settings.AppLanguage
import md.slaider.app.data.settings.LanguageStore

@HiltViewModel
class AppLanguageViewModel @Inject constructor(
    languageStore: LanguageStore,
) : ViewModel() {

    val language: StateFlow<AppLanguage> = languageStore.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.RU)
}
