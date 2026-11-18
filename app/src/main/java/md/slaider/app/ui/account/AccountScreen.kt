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

    val user = currentUser
    if (user == null) {
        LoggedOutContent(onNavigateToLogin = onNavigateToLogin, onNavigateToRegister = onNavigateToRegister)
    } else {
        LoggedInContent(
            user = user,
            viewModel = viewModel,
            onNavigateToWishlist = onNavigateToWishlist,
            onNavigateToOrderHistory = onNavigateToOrderHistory,
        )
    }
}

@Composable
private fun LoggedOutContent(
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
            text = "Вы не вошли в аккаунт",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )
        Text(
            text = "Войдите или зарегистрируйтесь, чтобы видеть историю заказов и отложенные товары.",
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
            Text("Войти")
        }
        OutlinedButton(
            onClick = onNavigateToRegister,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Зарегистрироваться")
        }
    }
}

@Composable
private fun LoggedInContent(
    user: User,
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
            text = "Личный кабинет",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 24.dp, bottom = 20.dp),
        )

        if (!isEditing) {
            Text(user.name, style = MaterialTheme.typography.titleMedium)
            Text(user.email, style = MaterialTheme.typography.bodyMedium, color = SlaiderTextSecondary)
            Text(user.phone, style = MaterialTheme.typography.bodyMedium, color = SlaiderTextSecondary)
            TextButton(onClick = viewModel::startEditing, modifier = Modifier.padding(top = 4.dp)) {
                Text("Редактировать профиль")
            }
        } else {
            OutlinedTextField(
                value = editName,
                onValueChange = viewModel::onEditNameChange,
                label = { Text("Имя") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
            OutlinedTextField(
                value = editPhone,
                onValueChange = viewModel::onEditPhoneChange,
                label = { Text("Телефон") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
            Row {
                Button(onClick = viewModel::saveProfile, enabled = !isSaving) {
                    Text("Сохранить")
                }
                TextButton(onClick = viewModel::cancelEditing, modifier = Modifier.padding(start = 8.dp)) {
                    Text("Отмена")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = SlaiderBorder)
        AccountMenuRow(label = "История заказов", icon = Icons.AutoMirrored.Outlined.ReceiptLong, onClick = onNavigateToOrderHistory)
        HorizontalDivider(color = SlaiderBorder)
        AccountMenuRow(label = "Отложенные товары", icon = Icons.Outlined.FavoriteBorder, onClick = onNavigateToWishlist)
        HorizontalDivider(color = SlaiderBorder)

        Spacer(modifier = Modifier.height(24.dp))

        TextButton(onClick = viewModel::logout) {
            Text("Выйти", color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = viewModel::onDeleteAccountClick) {
            Text("Удалить аккаунт", color = MaterialTheme.colorScheme.error)
        }
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteAccountConfirm,
            title = { Text("Удалить аккаунт?") },
            text = {
                Column {
                    Text("Вы потеряете доступ к истории заказов и отложенным товарам. Это действие нельзя отменить самостоятельно.")
                    if (deleteAccountError != null) {
                        Text(
                            text = deleteAccountError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDeleteAccount, enabled = !isDeletingAccount) {
                    Text(if (isDeletingAccount) "Удаление..." else "Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteAccountConfirm, enabled = !isDeletingAccount) {
                    Text("Отмена")
                }
            },
        )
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
