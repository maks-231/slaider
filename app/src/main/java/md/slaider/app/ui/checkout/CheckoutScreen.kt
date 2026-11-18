package md.slaider.app.ui.checkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun CheckoutScreen(
    onBack: () -> Unit,
    onOrderConfirmed: (Int) -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: CheckoutViewModel = hiltViewModel(),
) {
    val selectedDelivery by viewModel.selectedDelivery.collectAsState()
    val selectedPayment by viewModel.selectedPayment.collectAsState()
    val contactName by viewModel.contactName.collectAsState()
    val contactPhone by viewModel.contactPhone.collectAsState()
    val deliveryAddress by viewModel.deliveryAddress.collectAsState()
    val clarifyAddressWithOperator by viewModel.clarifyAddressWithOperator.collectAsState()
    val canSubmit by viewModel.canSubmit.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.orderConfirmedEvent.collect { orderId -> onOrderConfirmed(orderId) }
    }

    LaunchedEffect(Unit) {
        viewModel.navigateToLoginEvent.collect { onNavigateToLogin() }
    }

    LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                }
                Text("Оформление заказа", style = MaterialTheme.typography.titleLarge)
            }

            SectionTitle("Способ получения")
            DeliveryOption.entries.forEach { option ->
                OptionRow(
                    title = option.title,
                    description = option.description,
                    selected = option == selectedDelivery,
                    onClick = { viewModel.onDeliverySelected(option) },
                )
            }

            SectionTitle("Способ оплаты")
            PaymentOption.entries.forEach { option ->
                OptionRow(
                    title = option.title,
                    description = option.description,
                    selected = option == selectedPayment,
                    onClick = { viewModel.onPaymentSelected(option) },
                )
            }

            if (selectedDelivery != DeliveryOption.PICKUP) {
                SectionTitle("Адрес доставки")
                OutlinedTextField(
                    value = deliveryAddress,
                    onValueChange = viewModel::onDeliveryAddressChange,
                    label = { Text("Адрес (необязательно)") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                ) {
                    Checkbox(
                        checked = clarifyAddressWithOperator,
                        onCheckedChange = viewModel::onClarifyAddressWithOperatorChange,
                    )
                    Text(
                        "Уточню адрес у оператора по телефону",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlaiderTextSecondary,
                    )
                }
            }

            SectionTitle("Контактные данные")
            OutlinedTextField(
                value = contactName,
                onValueChange = viewModel::onContactNameChange,
                label = { Text("Имя") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
            OutlinedTextField(
                value = contactPhone,
                onValueChange = viewModel::onContactPhoneChange,
                label = { Text("Телефон") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            Button(
                onClick = viewModel::confirmOrder,
                enabled = canSubmit && !isSubmitting,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(if (isSubmitting) "Отправка..." else "Подтвердить заказ")
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun OptionRow(
    title: String,
    description: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else SlaiderBorder
    val bgColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f) else MaterialTheme.colorScheme.background

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlaiderTextSecondary,
                )
            }
        }
    }
}
