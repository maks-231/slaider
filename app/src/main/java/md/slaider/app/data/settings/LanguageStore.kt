package md.slaider.app.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class LanguageStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val languageKey = stringPreferencesKey("app_language")

    val languageFlow: Flow<AppLanguage> = dataStore.data.map { prefs ->
        AppLanguage.entries.firstOrNull { it.code == prefs[languageKey] } ?: AppLanguage.RU
    }

    suspend fun saveLanguage(language: AppLanguage) {
        dataStore.edit { it[languageKey] = language.code }
    }
}
