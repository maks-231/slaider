package md.slaider.app.ui.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.strings.text
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTerms: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val name by viewModel.name.collectAsState()
    val email by viewModel.email.collectAsState()
    val phone by viewModel.phone.collectAsState()
    val password by viewModel.password.collectAsState()
    val confirmPassword by viewModel.confirmPassword.collectAsState()
    val agreedToTerms by viewModel.agreedToTerms.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val conflictField by viewModel.conflictField.collectAsState()
    val passwordMismatch by viewModel.passwordMismatch.collectAsState()
    val canSubmit by viewModel.canSubmit.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.registerSucceeded.collect { onRegistered() }
    }

    LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        item {
            Text(
                text = loc(ru = "Регистрация", ro = "Înregistrare"),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 48.dp),
            )
            Text(
                text = loc(ru = "Создайте аккаунт, чтобы оформлять заказы быстрее", ro = "Creați un cont pentru a plasa comenzi mai rapid"),
                style = MaterialTheme.typography.bodyMedium,
                color = SlaiderTextSecondary,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )

            OutlinedTextField(
                value = name,
                onValueChange = viewModel::onNameChange,
                label = { Text(loc(ru = "Имя", ro = "Nume")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
            OutlinedTextField(
                value = email,
                onValueChange = viewModel::onEmailChange,
                label = { Text("Email") },
                singleLine = true,
                isError = conflictField == RegisterConflictField.EMAIL,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = viewModel::onPhoneChange,
                label = { Text(loc(ru = "Телефон", ro = "Telefon")) },
                singleLine = true,
                isError = conflictField == RegisterConflictField.PHONE,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
            OutlinedTextField(
                value = password,
                onValueChange = viewModel::onPasswordChange,
                label = { Text(loc(ru = "Пароль", ro = "Parolă")) },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) {
                                loc(ru = "Скрыть пароль", ro = "Ascunde parola")
                            } else {
                                loc(ru = "Показать пароль", ro = "Arată parola")
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                label = { Text(loc(ru = "Подтверждение пароля", ro = "Confirmarea parolei")) },
                singleLine = true,
                isError = passwordMismatch,
                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(
                            imageVector = if (confirmPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (confirmPasswordVisible) {
                                loc(ru = "Скрыть пароль", ro = "Ascunde parola")
                            } else {
                                loc(ru = "Показать пароль", ro = "Arată parola")
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (passwordMismatch) {
                Text(
                    text = loc(ru = "Пароли не совпадают", ro = "Parolele nu coincid"),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Checkbox(checked = agreedToTerms, onCheckedChange = viewModel::onAgreedToTermsChange)
                Text(
                    loc(
                        ru = "Я согласен с условиями использования и политикой конфиденциальности",
                        ro = "Sunt de acord cu termenii de utilizare și politica de confidențialitate",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = SlaiderTextSecondary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onNavigateToTerms),
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage?.text() ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Button(
                onClick = viewModel::register,
                enabled = canSubmit && !isLoading,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(loc(ru = "Зарегистрироваться", ro = "Înregistrare"))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${loc(ru = "Уже есть аккаунт?", ro = "Aveți deja un cont?")} ", color = SlaiderTextSecondary, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onNavigateToLogin) {
                    Text(loc(ru = "Войти", ro = "Autentificare"))
                }
            }
        }
    }
}
