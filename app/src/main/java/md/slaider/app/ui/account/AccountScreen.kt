package md.slaider.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.data.model.User
import md.slaider.app.data.settings.AppLanguage
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.strings.text
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun AccountScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToWishlist: () -> Unit,
    onNavigateToOrderHistory: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val language by viewModel.language.collectAsState()

    val user = currentUser
    if (user == null) {
        LoggedOutContent(
            language = language,
            onSelectLanguage = viewModel::setLanguage,
            onNavigateToLogin = onNavigateToLogin,
            onNavigateToRegister = onNavigateToRegister,
        )
    } else {
        LoggedInContent(
            user = user,
            language = language,
            viewModel = viewModel,
            onNavigateToWishlist = onNavigateToWishlist,
            onNavigateToOrderHistory = onNavigateToOrderHistory,
        )
    }
}

@Composable
private fun LoggedOutContent(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.PersonOutline,
            contentDescription = null,
            tint = SlaiderTextSecondary,
            modifier = Modifier.size(56.dp),
        )
        Text(
            text = loc(ru = "Вы не вошли в аккаунт", ro = "Nu sunteți autentificat"),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )
        Text(
            text = loc(
                ru = "Войдите или зарегистрируйтесь, чтобы видеть историю заказов и отложенные товары.",
                ro = "Autentificați-vă sau înregistrați-vă pentru a vedea istoricul comenzilor și produsele favorite.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = SlaiderTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 24.dp),
        )
        Button(
            onClick = onNavigateToLogin,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(loc(ru = "Войти", ro = "Autentificare"))
        }
        OutlinedButton(
            onClick = onNavigateToRegister,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(loc(ru = "Зарегистрироваться", ro = "Înregistrare"))
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = SlaiderBorder)
        LanguageRow(language = language, onSelect = onSelectLanguage)
    }
}

@Composable
private fun LoggedInContent(
    user: User,
    language: AppLanguage,
    viewModel: AccountViewModel,
    onNavigateToWishlist: () -> Unit,
    onNavigateToOrderHistory: () -> Unit,
) {
    val isEditing by viewModel.isEditing.collectAsState()
    val editName by viewModel.editName.collectAsState()
    val editPhone by viewModel.editPhone.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val showDeleteAccountConfirm by viewModel.showDeleteAccountConfirm.collectAsState()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsState()
    val deleteAccountError by viewModel.deleteAccountError.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(
            text = loc(ru = "Личный кабинет", ro = "Contul meu"),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 24.dp, bottom = 20.dp),
        )

        if (!isEditing) {
            Text(user.name, style = MaterialTheme.typography.titleMedium)
            Text(user.email, style = MaterialTheme.typography.bodyMedium, color = SlaiderTextSecondary)
            Text(user.phone, style = MaterialTheme.typography.bodyMedium, color = SlaiderTextSecondary)
            TextButton(onClick = viewModel::startEditing, modifier = Modifier.padding(top = 4.dp)) {
                Text(loc(ru = "Редактировать профиль", ro = "Editează profilul"))
            }
        } else {
            OutlinedTextField(
                value = editName,
                onValueChange = viewModel::onEditNameChange,
                label = { Text(loc(ru = "Имя", ro = "Nume")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
            OutlinedTextField(
                value = editPhone,
                onValueChange = viewModel::onEditPhoneChange,
                label = { Text(loc(ru = "Телефон", ro = "Telefon")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
            Row {
                Button(onClick = viewModel::saveProfile, enabled = !isSaving) {
                    Text(loc(ru = "Сохранить", ro = "Salvează"))
                }
                TextButton(onClick = viewModel::cancelEditing, modifier = Modifier.padding(start = 8.dp)) {
                    Text(loc(ru = "Отмена", ro = "Anulează"))
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = SlaiderBorder)
        AccountMenuRow(label = loc(ru = "История заказов", ro = "Istoricul comenzilor"), icon = Icons.AutoMirrored.Outlined.ReceiptLong, onClick = onNavigateToOrderHistory)
        HorizontalDivider(color = SlaiderBorder)
        AccountMenuRow(label = loc(ru = "Отложенные товары", ro = "Produse favorite"), icon = Icons.Outlined.FavoriteBorder, onClick = onNavigateToWishlist)
        HorizontalDivider(color = SlaiderBorder)
        LanguageRow(language = language, onSelect = viewModel::setLanguage)
        HorizontalDivider(color = SlaiderBorder)

        Spacer(modifier = Modifier.height(24.dp))

        TextButton(onClick = viewModel::logout) {
            Text(loc(ru = "Выйти", ro = "Ieșire"), color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = viewModel::onDeleteAccountClick) {
            Text(loc(ru = "Удалить аккаунт", ro = "Șterge contul"), color = MaterialTheme.colorScheme.error)
        }
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteAccountConfirm,
            title = { Text(loc(ru = "Удалить аккаунт?", ro = "Ștergeți contul?")) },
            text = {
                Column {
                    Text(
                        loc(
                            ru = "Вы потеряете доступ к истории заказов и отложенным товарам. Это действие нельзя отменить самостоятельно.",
                            ro = "Veți pierde accesul la istoricul comenzilor și produsele favorite. Această acțiune nu poate fi anulată singur.",
                        ),
                    )
                    if (deleteAccountError != null) {
                        Text(
                            text = deleteAccountError?.text() ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDeleteAccount, enabled = !isDeletingAccount) {
                    Text(
                        if (isDeletingAccount) loc(ru = "Удаление...", ro = "Se șterge...") else loc(ru = "Удалить", ro = "Șterge"),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteAccountConfirm, enabled = !isDeletingAccount) {
                    Text(loc(ru = "Отмена", ro = "Anulează"))
                }
            },
        )
    }
}

@Composable
private fun LanguageRow(language: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            loc(ru = "Язык каталога", ro = "Limba catalogului"),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        AppLanguage.entries.forEach { option ->
            val isSelected = option == language
            if (isSelected) {
                Button(
                    onClick = {},
                    modifier = Modifier.padding(start = 8.dp).height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(option.code.uppercase())
                }
            } else {
                OutlinedButton(
                    onClick = { onSelect(option) },
                    modifier = Modifier.padding(start = 8.dp).height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(option.code.uppercase())
                }
            }
        }
    }
}

@Composable
private fun AccountMenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = SlaiderTextSecondary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = SlaiderTextSecondary)
    }
}
