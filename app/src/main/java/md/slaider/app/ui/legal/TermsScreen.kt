package md.slaider.app.ui.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import md.slaider.app.ui.theme.SlaiderTextSecondary

// Draft copy, not legal advice — written to give the agreement checkbox on
// RegisterScreen somewhere to actually link to. Needs review by the store's
// own legal counsel before this app goes past internal testing (see
// plans/ROADMAP.md: a real privacy policy isn't a Phase 1 requirement, but
// the in-app checkbox referencing one with nothing behind it was worse).
private data class LegalSection(val heading: String, val body: String)

private val termsOfUse = listOf(
    LegalSection(
        "1. Общие положения",
        "Настоящие условия регулируют пользование мобильным приложением Slaider — " +
            "каталогом и сервисом оформления заказов сети магазинов электроники Slaider " +
            "(Молдова). Используя приложение, вы соглашаетесь с этими условиями.",
    ),
    LegalSection(
        "2. Регистрация и аккаунт",
        "Для оформления заказов и доступа к личному кабинету нужно создать аккаунт, " +
            "указав достоверные имя, email и номер телефона. Вы несёте ответственность " +
            "за сохранность пароля и за действия, совершённые через ваш аккаунт.",
    ),
    LegalSection(
        "3. Оформление заказа",
        "Отправка заказа через приложение — это заявка на покупку, а не подтверждённый " +
            "договор купли-продажи. Менеджер магазина свяжется с вами по указанному " +
            "телефону, чтобы подтвердить наличие товара, детали доставки и оплаты.",
    ),
    LegalSection(
        "4. Цены и наличие товара",
        "Цены и наличие товаров в приложении могут отличаться от фактических на момент " +
            "подтверждения заказа менеджером. Магазин вправе предложить замену или " +
            "отменить заказ, если товара нет в наличии.",
    ),
    LegalSection(
        "5. Оплата и доставка",
        "Оплата производится наличными или картой в момент получения заказа — курьеру, " +
            "в пункте самовывоза или через службу доставки. Онлайн-оплата через " +
            "приложение не предусмотрена.",
    ),
    LegalSection(
        "6. Изменение условий",
        "Магазин вправе изменять эти условия. Актуальная версия всегда доступна в этом " +
            "разделе приложения.",
    ),
)

private val privacyPolicy = listOf(
    LegalSection(
        "1. Какие данные мы собираем",
        "При регистрации — имя, email, номер телефона. При оформлении заказа — " +
            "дополнительно адрес доставки (если вы его указали) и контактные данные " +
            "для связи по заказу.",
    ),
    LegalSection(
        "2. Как мы используем данные",
        "Данные используются для создания и обслуживания аккаунта, оформления и " +
            "доставки заказов, связи с вами по вопросам заказа, а также для хранения " +
            "истории заказов и списка отложенных товаров.",
    ),
    LegalSection(
        "3. Хранение данных",
        "Данные хранятся на сервере магазина Slaider и не передаются третьим лицам, " +
            "кроме случаев, необходимых для доставки заказа (например, службе доставки).",
    ),
    LegalSection(
        "4. Ваши права",
        "Вы можете в любой момент изменить имя и телефон в личном кабинете, а также " +
            "удалить аккаунт в разделе «Аккаунт» → «Удалить аккаунт». Удаление аккаунта " +
            "закрывает доступ к вашим личным данным через приложение.",
    ),
    LegalSection(
        "5. Контакты",
        "По вопросам обработки персональных данных вы можете обратиться в магазин " +
            "Slaider по контактам, указанным на сайте slaider.md.",
    ),
)

@Composable
fun TermsScreen(onBack: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                }
                Text("Условия и конфиденциальность", style = MaterialTheme.typography.titleLarge)
            }

            Text(
                text = "Черновая версия — до публикации в Play Store должна быть проверена юристом.",
                style = MaterialTheme.typography.bodySmall,
                color = SlaiderTextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
            )

            SectionHeading("Условия использования")
        }

        items(termsOfUse) { section -> LegalSectionBlock(section) }

        item { SectionHeading("Политика конфиденциальности") }

        items(privacyPolicy) { section -> LegalSectionBlock(section) }

        item { Text("", modifier = Modifier.padding(bottom = 24.dp)) }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun LegalSectionBlock(section: LegalSection) {
    Text(
        text = section.heading,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
    Text(
        text = section.body,
        style = MaterialTheme.typography.bodyMedium,
        color = SlaiderTextSecondary,
    )
}
