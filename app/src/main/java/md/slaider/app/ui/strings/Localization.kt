package md.slaider.app.ui.strings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import md.slaider.app.data.settings.AppLanguage

val LocalAppLanguage = compositionLocalOf { AppLanguage.RU }

@Composable
fun loc(ru: String, ro: String): String =
    if (LocalAppLanguage.current == AppLanguage.RO) ro else ru

data class Localized(val ru: String, val ro: String)

@Composable
fun Localized.resolve(): String = loc(ru = ru, ro = ro)

enum class UiError {
    INVALID_CREDENTIALS,
    ORDER_SUBMIT_FAILED,
    ACCOUNT_DELETE_FAILED,
    EMAIL_TAKEN,
    PHONE_TAKEN,
    EMAIL_OR_PHONE_TAKEN,
    REGISTER_FAILED,
}

@Composable
fun UiError.text(): String = when (this) {
    UiError.INVALID_CREDENTIALS -> loc(
        ru = "Неверный email или пароль",
        ro = "Email sau parolă incorectă",
    )
    UiError.ORDER_SUBMIT_FAILED -> loc(
        ru = "Не удалось отправить заявку — проверьте соединение и попробуйте снова",
        ro = "Nu s-a putut trimite cererea — verificați conexiunea și încercați din nou",
    )
    UiError.ACCOUNT_DELETE_FAILED -> loc(
        ru = "Не удалось удалить аккаунт — проверьте соединение и попробуйте снова",
        ro = "Nu s-a putut șterge contul — verificați conexiunea și încercați din nou",
    )
    UiError.EMAIL_TAKEN -> loc(
        ru = "Этот email уже зарегистрирован",
        ro = "Acest email este deja înregistrat",
    )
    UiError.PHONE_TAKEN -> loc(
        ru = "Этот номер телефона уже зарегистрирован",
        ro = "Acest număr de telefon este deja înregistrat",
    )
    UiError.EMAIL_OR_PHONE_TAKEN -> loc(
        ru = "Этот email или номер телефона уже зарегистрирован",
        ro = "Acest email sau număr de telefon este deja înregistrat",
    )
    UiError.REGISTER_FAILED -> loc(
        ru = "Не удалось зарегистрироваться — проверьте соединение и попробуйте снова",
        ro = "Nu s-a putut finaliza înregistrarea — verificați conexiunea și încercați din nou",
    )
}
