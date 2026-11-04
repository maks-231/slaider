package md.slaider.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun AccountStubScreen() {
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
            text = "Аккаунт появится позже",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )
        Text(
            text = "Сейчас приложение работает в гостевом режиме. Регистрация, вход и " +
                "личный кабинет появятся на следующем этапе разработки.",
            style = MaterialTheme.typography.bodyMedium,
            color = SlaiderTextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}
