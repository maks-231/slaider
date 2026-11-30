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
import md.slaider.app.ui.strings.Localized
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.strings.resolve
import md.slaider.app.ui.theme.SlaiderTextSecondary

// Draft copy, not legal advice — written to give the agreement checkbox on
// RegisterScreen somewhere to actually link to. Needs review by the store's
// own legal counsel before this app goes past internal testing (see
// plans/ROADMAP.md: a real privacy policy isn't a Phase 1 requirement, but
// the in-app checkbox referencing one with nothing behind it was worse).
// The Romanian text (added 2026-11-30) is a best-effort machine translation
// of the same draft — carries the exact same "needs legal review" caveat,
// translating a draft doesn't make it less of one.
private data class LegalSection(val heading: Localized, val body: Localized)

private val termsOfUse = listOf(
    LegalSection(
        Localized("1. Общие положения", "1. Dispoziții generale"),
        Localized(
            "Настоящие условия («Условия») регулируют пользование мобильным приложением " +
                "Slaider («Приложение») — каталогом товаров и сервисом оформления заказов " +
                "сети магазинов электроники Slaider (Республика Молдова, далее — «Магазин»). " +
                "Устанавливая и используя Приложение, вы подтверждаете, что прочитали, " +
                "поняли и принимаете настоящие Условия в полном объёме. Если вы не согласны " +
                "с каким-либо из положений, пожалуйста, не пользуйтесь Приложением.",
            "Prezentele condiții («Condițiile») reglementează utilizarea aplicației mobile " +
                "Slaider («Aplicația») — catalogul de produse și serviciul de plasare a " +
                "comenzilor al rețelei de magazine de electronice Slaider (Republica Moldova, " +
                "denumită în continuare «Magazinul»). Instalând și utilizând Aplicația, " +
                "confirmați că ați citit, înțeles și acceptat integral prezentele Condiții. " +
                "Dacă nu sunteți de acord cu vreuna dintre prevederi, vă rugăm să nu " +
                "utilizați Aplicația.",
        ),
    ),
    LegalSection(
        Localized("2. Регистрация и учётная запись", "2. Înregistrarea și contul"),
        Localized(
            "Для оформления заказов, доступа к истории заказов и списку отложенных товаров " +
                "необходимо создать учётную запись, указав достоверные имя, адрес электронной " +
                "почты и номер телефона. Приложением могут пользоваться лица, достигшие " +
                "возраста, с которого по законодательству Республики Молдова допускается " +
                "самостоятельное заключение сделок такого рода, либо с согласия законных " +
                "представителей. Вы несёте полную ответственность за достоверность указанных " +
                "данных, за сохранность пароля учётной записи и за любые действия, " +
                "совершённые через вашу учётную запись. Один адрес электронной почты и один " +
                "номер телефона могут быть привязаны только к одной учётной записи. Магазин " +
                "вправе деактивировать учётную запись при нарушении настоящих Условий.",
            "Pentru plasarea comenzilor, accesul la istoricul comenzilor și lista de produse " +
                "favorite este necesar să creați un cont, indicând nume, adresă de email și " +
                "număr de telefon reale. Aplicația poate fi utilizată de persoane care au " +
                "atins vârsta de la care, conform legislației Republicii Moldova, este permisă " +
                "încheierea de sine stătătoare a unor astfel de tranzacții, sau cu acordul " +
                "reprezentanților legali. Sunteți pe deplin responsabil pentru veridicitatea " +
                "datelor indicate, pentru păstrarea parolei contului și pentru orice acțiuni " +
                "efectuate prin contul dumneavoastră. O adresă de email și un număr de telefon " +
                "pot fi asociate unui singur cont. Magazinul are dreptul să dezactiveze contul " +
                "în caz de încălcare a prezentelor Condiții.",
        ),
    ),
    LegalSection(
        Localized("3. Каталог и цены", "3. Catalogul și prețurile"),
        Localized(
            "Информация о товарах (описание, характеристики, наличие, цена) приводится в " +
                "Приложении на основании данных Магазина и может содержать неточности либо " +
                "устаревать быстрее, чем обновляется каталог. Цены указаны в молдавских леях " +
                "(Lei) и могут изменяться без предварительного уведомления. Если цена товара " +
                "не указана («Цена по запросу»), её можно уточнить у менеджера Магазина.",
            "Informațiile despre produse (descriere, caracteristici, disponibilitate, preț) " +
                "sunt prezentate în Aplicație pe baza datelor Magazinului și pot conține " +
                "inexactități sau se pot actualiza mai lent decât catalogul real. Prețurile " +
                "sunt indicate în lei moldovenești (Lei) și se pot modifica fără notificare " +
                "prealabilă. Dacă prețul unui produs nu este indicat («Preț la cerere»), " +
                "acesta poate fi clarificat cu managerul Magazinului.",
        ),
    ),
    LegalSection(
        Localized("4. Оформление заказа", "4. Plasarea comenzii"),
        Localized(
            "Отправка заказа через Приложение является заявкой на покупку (офертой со " +
                "стороны покупателя) и не считается заключённым договором купли-продажи до " +
                "её подтверждения Магазином. После оформления заявки менеджер Магазина " +
                "свяжется с вами по указанному номеру телефона, чтобы подтвердить наличие и " +
                "итоговую стоимость товара, способ и адрес доставки, а также способ оплаты. " +
                "Магазин вправе отказать в исполнении заявки при отсутствии товара, " +
                "невозможности связаться с покупателем в разумный срок или при подозрении на " +
                "недобросовестное оформление заказа.",
            "Trimiterea unei comenzi prin Aplicație reprezintă o cerere de cumpărare (ofertă " +
                "din partea cumpărătorului) și nu este considerată un contract de " +
                "vânzare-cumpărare încheiat până la confirmarea acesteia de către Magazin. " +
                "După plasarea cererii, managerul Magazinului vă va contacta la numărul de " +
                "telefon indicat pentru a confirma disponibilitatea și costul final al " +
                "produsului, modul și adresa de livrare, precum și modalitatea de plată. " +
                "Magazinul are dreptul să refuze executarea cererii în cazul lipsei " +
                "produsului, imposibilității de a contacta cumpărătorul într-un termen " +
                "rezonabil sau în cazul suspiciunii de plasare necinstită a comenzii.",
        ),
    ),
    LegalSection(
        Localized("5. Оплата", "5. Plata"),
        Localized(
            "Оплата производится наличными денежными средствами либо банковской картой " +
                "непосредственно в момент получения заказа — курьеру, в пункте самовывоза " +
                "или в точке выдачи службы доставки. Предварительная онлайн-оплата через " +
                "Приложение на данный момент не предусмотрена.",
            "Plata se efectuează în numerar sau cu cardul bancar direct în momentul primirii " +
                "comenzii — curierului, la punctul de ridicare personală sau la punctul de " +
                "livrare al serviciului de curierat. Plata online prealabilă prin Aplicație " +
                "nu este disponibilă în prezent.",
        ),
    ),
    LegalSection(
        Localized("6. Доставка", "6. Livrarea"),
        Localized(
            "Магазин предлагает несколько способов получения заказа: самовывоз из магазина " +
                "в Бельцах, доставка по Бельцам и Кишинёву, доставка курьером Slaider по " +
                "северу Молдовы, а также отправка через службу Nova Poshta по всей " +
                "территории страны. Условия и ориентировочные сроки доставки по каждому " +
                "способу приведены при оформлении заказа и могут уточняться менеджером.",
            "Magazinul oferă mai multe moduri de primire a comenzii: ridicare personală din " +
                "magazinul din Bălți, livrare în Bălți și Chișinău, livrare prin curierul " +
                "SlaideR în nordul Moldovei, precum și expediere prin serviciul Nova Poshta " +
                "pe întreg teritoriul țării. Condițiile și termenele estimative de livrare " +
                "pentru fiecare mod sunt indicate la plasarea comenzii și pot fi clarificate " +
                "de manager.",
        ),
    ),
    LegalSection(
        Localized("7. Отказ от заказа и возврат товара", "7. Renunțarea la comandă și returul produsului"),
        Localized(
            "Вы вправе отказаться от заявки на заказ в любой момент до её подтверждения " +
                "Магазином, сообщив об этом менеджеру. Возврат и обмен товара надлежащего и " +
                "ненадлежащего качества после его получения осуществляются в соответствии с " +
                "законодательством Республики Молдова о защите прав потребителей и " +
                "внутренними правилами Магазина, действующими на момент покупки.",
            "Aveți dreptul să renunțați la cererea de comandă în orice moment până la " +
                "confirmarea acesteia de către Magazin, anunțând managerul. Returul și " +
                "schimbul produselor de calitate corespunzătoare și necorespunzătoare după " +
                "primirea acestora se efectuează în conformitate cu legislația Republicii " +
                "Moldova privind protecția drepturilor consumatorilor și regulile interne " +
                "ale Magazinului, valabile la momentul achiziției.",
        ),
    ),
    LegalSection(
        Localized("8. Отложенные товары", "8. Produse favorite"),
        Localized(
            "Добавление товара в раздел «Отложенные товары» носит справочный характер и не " +
                "является резервированием товара, бронированием цены или наличия.",
            "Adăugarea unui produs în secțiunea «Produse favorite» are caracter informativ " +
                "și nu reprezintă o rezervare a produsului, a prețului sau a disponibilității.",
        ),
    ),
    LegalSection(
        Localized("9. Интеллектуальная собственность", "9. Proprietatea intelectuală"),
        Localized(
            "Название, логотип, дизайн, тексты, фотографии товаров и иные материалы " +
                "Приложения являются собственностью Магазина либо используются им на " +
                "законных основаниях. Копирование и использование этих материалов без " +
                "письменного согласия Магазина не допускается, за исключением случаев, " +
                "прямо разрешённых законом.",
            "Denumirea, logo-ul, designul, textele, fotografiile produselor și alte " +
                "materiale ale Aplicației sunt proprietatea Magazinului sau sunt utilizate de " +
                "acesta în temei legal. Copierea și utilizarea acestor materiale fără acordul " +
                "scris al Magazinului nu sunt permise, cu excepția cazurilor expres permise " +
                "de lege.",
        ),
    ),
    LegalSection(
        Localized("10. Ограничение ответственности", "10. Limitarea răspunderii"),
        Localized(
            "Приложение предоставляется «как есть». Магазин не гарантирует бесперебойную и " +
                "безошибочную работу Приложения и не несёт ответственности за убытки, " +
                "возникшие вследствие временной недоступности сервиса, технических сбоев, " +
                "неточностей каталога или действий третьих лиц (служб доставки, платёжных " +
                "посредников и т. д.), за исключением случаев, предусмотренных " +
                "законодательством.",
            "Aplicația este furnizată «ca atare». Magazinul nu garantează funcționarea " +
                "neîntreruptă și fără erori a Aplicației și nu este responsabil pentru " +
                "pierderile survenite ca urmare a indisponibilității temporare a serviciului, " +
                "defecțiunilor tehnice, inexactităților din catalog sau acțiunilor terților " +
                "(servicii de livrare, intermediari de plată etc.), cu excepția cazurilor " +
                "prevăzute de legislație.",
        ),
    ),
    LegalSection(
        Localized("11. Применимое право", "11. Legea aplicabilă"),
        Localized(
            "Настоящие Условия регулируются законодательством Республики Молдова. Споры, " +
                "не урегулированные путём переговоров, разрешаются в порядке, установленном " +
                "законодательством Республики Молдова.",
            "Prezentele Condiții sunt reglementate de legislația Republicii Moldova. " +
                "Litigiile nesoluționate pe cale amiabilă se soluționează în modul stabilit " +
                "de legislația Republicii Moldova.",
        ),
    ),
    LegalSection(
        Localized("12. Изменение условий", "12. Modificarea condițiilor"),
        Localized(
            "Магазин вправе в одностороннем порядке изменять настоящие Условия. Новая " +
                "редакция вступает в силу с момента публикации в этом разделе Приложения. " +
                "Продолжение использования Приложения после внесения изменений означает " +
                "согласие с обновлённой редакцией.",
            "Magazinul are dreptul să modifice unilateral prezentele Condiții. Noua ediție " +
                "intră în vigoare din momentul publicării în această secțiune a Aplicației. " +
                "Continuarea utilizării Aplicației după introducerea modificărilor înseamnă " +
                "acceptarea ediției actualizate.",
        ),
    ),
    LegalSection(
        Localized("13. Контакты", "13. Contacte"),
        Localized(
            "По всем вопросам, связанным с настоящими Условиями, вы можете обратиться в " +
                "Магазин Slaider по контактным данным, указанным на сайте slaider.md.",
            "Pentru orice întrebări legate de prezentele Condiții, vă puteți adresa " +
                "Magazinului Slaider la datele de contact indicate pe site-ul slaider.md.",
        ),
    ),
)

private val privacyPolicy = listOf(
    LegalSection(
        Localized("1. Оператор персональных данных", "1. Operatorul de date cu caracter personal"),
        Localized(
            "Оператором персональных данных, обрабатываемых через Приложение, является " +
                "Магазин Slaider (Республика Молдова). Настоящая Политика конфиденциальности " +
                "(«Политика») описывает, какие данные собираются, как и зачем используются, " +
                "кому могут передаваться и какие права есть у пользователя Приложения.",
            "Operator al datelor cu caracter personal prelucrate prin Aplicație este " +
                "Magazinul Slaider (Republica Moldova). Prezenta Politică de confidențialitate " +
                "(«Politica») descrie ce date sunt colectate, cum și în ce scop sunt " +
                "utilizate, cui pot fi transmise și ce drepturi are utilizatorul Aplicației.",
        ),
    ),
    LegalSection(
        Localized("2. Какие данные мы собираем", "2. Ce date colectăm"),
        Localized(
            "Данные учётной записи: имя, адрес электронной почты, номер телефона, " +
                "хранящийся в защищённом виде пароль. Данные заказа: состав заказа, способ " +
                "доставки и оплаты, адрес доставки (если вы его указали), контактные имя и " +
                "телефон для связи по конкретному заказу. Данные использования: список " +
                "отложенных товаров, история заказов.",
            "Date de cont: nume, adresă de email, număr de telefon, parolă stocată în formă " +
                "securizată. Date de comandă: conținutul comenzii, modul de livrare și " +
                "plată, adresa de livrare (dacă ați indicat-o), numele și telefonul de " +
                "contact pentru comanda respectivă. Date de utilizare: lista de produse " +
                "favorite, istoricul comenzilor.",
        ),
    ),
    LegalSection(
        Localized("3. Правовые основания и цели обработки", "3. Temeiurile legale și scopurile prelucrării"),
        Localized(
            "Данные учётной записи обрабатываются на основании вашего согласия, " +
                "выраженного при регистрации. Данные заказа обрабатываются в целях " +
                "исполнения договора — оформления, обработки и доставки заказа, а также " +
                "связи с вами по его поводу. Обезличенная статистика использования может " +
                "обрабатываться в целях улучшения работы Приложения на основании законного " +
                "интереса Магазина.",
            "Datele de cont sunt prelucrate în baza consimțământului dumneavoastră, exprimat " +
                "la înregistrare. Datele de comandă sunt prelucrate în scopul executării " +
                "contractului — plasarea, procesarea și livrarea comenzii, precum și " +
                "comunicarea cu dumneavoastră în legătură cu aceasta. Statisticile " +
                "anonimizate de utilizare pot fi prelucrate în scopul îmbunătățirii " +
                "funcționării Aplicației în baza interesului legitim al Magazinului.",
        ),
    ),
    LegalSection(
        Localized("4. Срок хранения", "4. Termenul de păstrare"),
        Localized(
            "Данные учётной записи и заказов хранятся на протяжении всего времени " +
                "существования учётной записи. При удалении учётной записи (раздел " +
                "«Аккаунт» → «Удалить аккаунт») доступ к личным данным через Приложение " +
                "прекращается; данные о совершённых заказах могут храниться дополнительно в " +
                "течение срока, установленного законодательством (в т.ч. налоговым и " +
                "бухгалтерским учётом).",
            "Datele de cont și de comenzi sunt păstrate pe toată durata existenței contului. " +
                "La ștergerea contului (secțiunea «Cont» → «Șterge contul») accesul la " +
                "datele personale prin Aplicație încetează; datele privind comenzile " +
                "efectuate pot fi păstrate suplimentar pe durata stabilită de legislație " +
                "(inclusiv evidența fiscală și contabilă).",
        ),
    ),
    LegalSection(
        Localized("5. Передача данных третьим лицам", "5. Transmiterea datelor către terți"),
        Localized(
            "Магазин не продаёт и не передаёт персональные данные для целей рекламы " +
                "третьих лиц. Данные, необходимые для доставки заказа (имя, телефон, адрес), " +
                "могут передаваться выбранной службе доставки (например, Nova Poshta) " +
                "исключительно в объёме, необходимом для выполнения доставки.",
            "Magazinul nu vinde și nu transmite datele cu caracter personal în scopuri " +
                "publicitare ale terților. Datele necesare pentru livrarea comenzii (nume, " +
                "telefon, adresă) pot fi transmise serviciului de livrare ales (de exemplu, " +
                "Nova Poshta) exclusiv în volumul necesar pentru efectuarea livrării.",
        ),
    ),
    LegalSection(
        Localized("6. Хранение и защита данных", "6. Păstrarea și protecția datelor"),
        Localized(
            "Данные хранятся на сервере Магазина. Пароль учётной записи хранится только в " +
                "виде необратимого криптографического хеша и не может быть просмотрен " +
                "Магазином в открытом виде. Доступ к серверу и административной панели " +
                "заказов защищён паролем и ограничен сотрудниками Магазина, которым он " +
                "необходим по роду деятельности.",
            "Datele sunt stocate pe serverul Magazinului. Parola contului este păstrată doar " +
                "sub forma unui hash criptografic ireversibil și nu poate fi vizualizată de " +
                "Magazin în formă deschisă. Accesul la server și la panoul administrativ al " +
                "comenzilor este protejat prin parolă și limitat la angajații Magazinului " +
                "care au nevoie de acesta pentru activitatea lor.",
        ),
    ),
    LegalSection(
        Localized("7. Ваши права", "7. Drepturile dumneavoastră"),
        Localized(
            "Вы вправе в любой момент: ознакомиться с данными своей учётной записи в " +
                "разделе «Аккаунт»; исправить имя и номер телефона там же; запросить у " +
                "Магазина информацию об обрабатываемых данных по заказам; удалить учётную " +
                "запись через «Аккаунт» → «Удалить аккаунт». Вы также вправе обратиться с " +
                "жалобой в Национальный центр по защите персональных данных Республики " +
                "Молдова (Centrul Național pentru Protecția Datelor cu Caracter Personal), " +
                "если считаете, что ваши права нарушены.",
            "Aveți dreptul, în orice moment: să consultați datele contului dumneavoastră în " +
                "secțiunea «Cont»; să corectați numele și numărul de telefon tot acolo; să " +
                "solicitați Magazinului informații despre datele prelucrate privind " +
                "comenzile; să ștergeți contul prin «Cont» → «Șterge contul». De asemenea, " +
                "aveți dreptul să depuneți o plângere la Centrul Național pentru Protecția " +
                "Datelor cu Caracter Personal al Republicii Moldova, dacă considerați că " +
                "drepturile dumneavoastră au fost încălcate.",
        ),
    ),
    LegalSection(
        Localized("8. Данные несовершеннолетних", "8. Datele minorilor"),
        Localized(
            "Приложение не предназначено для лиц, не достигших возраста, с которого по " +
                "законодательству Республики Молдова допускается самостоятельная обработка " +
                "персональных данных в целях регистрации учётной записи. Если вам стало " +
                "известно о регистрации такой учётной записи без согласия законного " +
                "представителя, пожалуйста, сообщите об этом Магазину.",
            "Aplicația nu este destinată persoanelor care nu au atins vârsta de la care, " +
                "conform legislației Republicii Moldova, este permisă prelucrarea de sine " +
                "stătătoare a datelor cu caracter personal în scopul înregistrării unui cont. " +
                "Dacă aflați despre înregistrarea unui astfel de cont fără acordul " +
                "reprezentantului legal, vă rugăm să anunțați Magazinul.",
        ),
    ),
    LegalSection(
        Localized("9. Хранение данных на устройстве", "9. Stocarea datelor pe dispozitiv"),
        Localized(
            "Приложение хранит на вашем устройстве токен сессии (для автоматического " +
                "входа) и локальную копию корзины и каталога — для работы без постоянного " +
                "подключения к сети. Эти данные не передаются третьим лицам и удаляются при " +
                "удалении приложения с устройства.",
            "Aplicația stochează pe dispozitivul dumneavoastră un token de sesiune (pentru " +
                "autentificare automată) și o copie locală a coșului și catalogului — pentru " +
                "funcționarea fără conexiune permanentă la rețea. Aceste date nu sunt " +
                "transmise terților și sunt șterse la dezinstalarea aplicației de pe " +
                "dispozitiv.",
        ),
    ),
    LegalSection(
        Localized("10. Изменение политики", "10. Modificarea politicii"),
        Localized(
            "Магазин вправе обновлять настоящую Политику. Актуальная редакция всегда " +
                "доступна в этом разделе Приложения; дата последнего существенного " +
                "изменения будет указываться отдельно после первой публикации финальной " +
                "версии.",
            "Magazinul are dreptul să actualizeze prezenta Politică. Ediția actuală este " +
                "întotdeauna disponibilă în această secțiune a Aplicației; data ultimei " +
                "modificări semnificative va fi indicată separat după prima publicare a " +
                "versiunii finale.",
        ),
    ),
    LegalSection(
        Localized("11. Контакты", "11. Contacte"),
        Localized(
            "По вопросам обработки персональных данных вы можете обратиться в Магазин " +
                "Slaider по контактным данным, указанным на сайте slaider.md.",
            "Pentru întrebări privind prelucrarea datelor cu caracter personal, vă puteți " +
                "adresa Magazinului Slaider la datele de contact indicate pe site-ul " +
                "slaider.md.",
        ),
    ),
)

@Composable
fun TermsScreen(onBack: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = loc(ru = "Назад", ro = "Înapoi"))
                }
                Text(loc(ru = "Условия и конфиденциальность", ro = "Condiții și confidențialitate"), style = MaterialTheme.typography.titleLarge)
            }

            Text(
                text = loc(
                    ru = "Черновая версия — до публикации в Play Store должна быть проверена юристом.",
                    ro = "Versiune provizorie — trebuie verificată de un jurist înainte de publicarea în Play Store.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = SlaiderTextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
            )

            SectionHeading(loc(ru = "Условия использования", ro = "Condiții de utilizare"))
        }

        items(termsOfUse) { section -> LegalSectionBlock(section) }

        item { SectionHeading(loc(ru = "Политика конфиденциальности", ro = "Politica de confidențialitate")) }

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
        text = section.heading.resolve(),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
    Text(
        text = section.body.resolve(),
        style = MaterialTheme.typography.bodyMedium,
        color = SlaiderTextSecondary,
    )
}
