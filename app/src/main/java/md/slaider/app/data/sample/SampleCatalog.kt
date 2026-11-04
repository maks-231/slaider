package md.slaider.app.data.sample

import md.slaider.app.R
import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.CategoryIcon
import md.slaider.app.data.model.Product
import md.slaider.app.data.model.ProductSpec

/**
 * Hardcoded catalog for Phase 1 — no backend, no network. Mirrors the sample
 * products from the Figma prototype so the app's UX can be demoed end to end.
 */
object SampleCatalog {

    const val CATEGORY_LAPTOPS = "laptops"
    const val CATEGORY_DESKTOPS = "desktops"
    const val CATEGORY_NETWORKING = "networking"
    const val CATEGORY_APPLIANCES = "appliances"
    const val CATEGORY_SURVEILLANCE = "surveillance"
    const val CATEGORY_AUDIO = "audio"

    val categories: List<Category> = listOf(
        Category(CATEGORY_LAPTOPS, "Ноутбуки", CategoryIcon.LAPTOPS),
        Category(CATEGORY_DESKTOPS, "Компьютеры", CategoryIcon.DESKTOPS),
        Category(CATEGORY_NETWORKING, "Сети", CategoryIcon.NETWORKING),
        Category(CATEGORY_APPLIANCES, "Бытовая техника", CategoryIcon.APPLIANCES),
        Category(CATEGORY_SURVEILLANCE, "Видеонаблюдение", CategoryIcon.SURVEILLANCE),
        Category(CATEGORY_AUDIO, "Аудиотехника", CategoryIcon.AUDIO),
    )

    val products: List<Product> = listOf(
        Product(
            id = "ram-apacer-4gb",
            categoryId = CATEGORY_DESKTOPS,
            brand = "Apacer",
            title = "4GB DDR4 - 2666MHz SODIMM Apacer PC21300, CL19, 260pin DIMM 1.2V",
            listTitle = "4GB DDR4 SODIMM Apacer",
            priceLei = 952,
            availability = Availability.IN_STOCK,
            stockQuantity = 3,
            sku = "10012831",
            specs = listOf(
                ProductSpec("Объём", "4 GB"),
                ProductSpec("Тип", "Одна планка"),
                ProductSpec("Частота", "2666 MHz"),
                ProductSpec("Тип памяти", "DDR4"),
                ProductSpec("Форм-фактор", "SO-DIMM"),
                ProductSpec("Напряжение", "1.2V"),
            ),
            description = "Модули SO-DIMM от Apacer обеспечивают более высокую производительность " +
                "для ноутбуков и компактных ПК, совместимы с большинством современных устройств.",
            imageRes = R.drawable.product_ram,
        ),
        Product(
            id = "laptop-lenovo-ideapad3",
            categoryId = CATEGORY_LAPTOPS,
            brand = "Lenovo",
            title = "Ноутбук Lenovo IdeaPad 3 15.6\"",
            listTitle = "Lenovo IdeaPad 3 15.6\"",
            priceLei = 9480,
            availability = Availability.IN_STOCK,
            stockQuantity = 5,
            sku = "10012902",
            specs = listOf(
                ProductSpec("Экран", "15.6\" Full HD IPS"),
                ProductSpec("Процессор", "AMD Ryzen 5 5500U"),
                ProductSpec("Память", "8 GB DDR4"),
                ProductSpec("Накопитель", "512 GB SSD"),
                ProductSpec("Видеокарта", "AMD Radeon Graphics"),
                ProductSpec("ОС", "без ОС"),
            ),
            description = "Lenovo IdeaPad 3 — сбалансированный ноутбук для учёбы и работы: " +
                "лёгкий корпус, быстрый SSD и целый день автономной работы.",
            imageRes = R.drawable.product_laptop_lenovo,
        ),
        Product(
            id = "laptop-hp-pavilion14",
            categoryId = CATEGORY_LAPTOPS,
            brand = "HP",
            title = "Ноутбук HP Pavilion 14 Ryzen 5",
            listTitle = "HP Pavilion 14 Ryzen 5",
            priceLei = 11200,
            availability = Availability.ON_ORDER,
            stockQuantity = null,
            sku = "10012911",
            specs = listOf(
                ProductSpec("Экран", "14\" Full HD IPS"),
                ProductSpec("Процессор", "AMD Ryzen 5 7430U"),
                ProductSpec("Память", "16 GB DDR4"),
                ProductSpec("Накопитель", "512 GB SSD"),
                ProductSpec("Видеокарта", "AMD Radeon Graphics"),
                ProductSpec("ОС", "без ОС"),
            ),
            description = "HP Pavilion 14 сочетает компактный корпус с производительным Ryzen 5 " +
                "и ярким IPS-экраном — удобен в поездках и на каждый день.",
            imageRes = R.drawable.product_laptop_hp,
        ),
        Product(
            id = "laptop-asus-vivobook15",
            categoryId = CATEGORY_LAPTOPS,
            brand = "Asus",
            title = "Ноутбук Asus VivoBook 15 i5",
            listTitle = "Asus VivoBook 15 i5",
            priceLei = 10650,
            availability = Availability.IN_STOCK,
            stockQuantity = 2,
            sku = "10012920",
            specs = listOf(
                ProductSpec("Экран", "15.6\" Full HD IPS"),
                ProductSpec("Процессор", "Intel Core i5-1235U"),
                ProductSpec("Память", "8 GB DDR4"),
                ProductSpec("Накопитель", "512 GB SSD"),
                ProductSpec("Видеокарта", "Intel Iris Xe"),
                ProductSpec("ОС", "без ОС"),
            ),
            description = "Asus VivoBook 15 — стильный ноутбук с современным процессором Intel " +
                "и металлическим корпусом, подойдёт для работы и мультимедиа.",
            imageRes = R.drawable.product_laptop_asus,
        ),
        Product(
            id = "ssd-kingston-240gb",
            categoryId = CATEGORY_DESKTOPS,
            brand = "Kingston",
            title = "SSD Kingston A400 240GB 2.5\" SATA III",
            listTitle = "SSD Kingston 240GB",
            priceLei = 890,
            availability = Availability.IN_STOCK,
            stockQuantity = 8,
            sku = "10012935",
            specs = listOf(
                ProductSpec("Объём", "240 GB"),
                ProductSpec("Форм-фактор", "2.5\""),
                ProductSpec("Интерфейс", "SATA III 6 Gb/s"),
                ProductSpec("Скорость чтения", "до 500 MB/s"),
                ProductSpec("Скорость записи", "до 350 MB/s"),
            ),
            description = "SSD Kingston A400 ускоряет загрузку системы и программ по сравнению " +
                "с обычным жёстким диском — простой и недорогой апгрейд для ноутбука или ПК.",
            imageRes = R.drawable.product_ssd,
        ),
        Product(
            id = "headphones-jbl-tune510bt",
            categoryId = CATEGORY_AUDIO,
            brand = "JBL",
            title = "Наушники беспроводные JBL Tune 510BT",
            listTitle = "JBL Tune 510BT",
            priceLei = 780,
            availability = Availability.IN_STOCK,
            stockQuantity = 6,
            sku = "10012948",
            specs = listOf(
                ProductSpec("Тип", "Накладные, беспроводные"),
                ProductSpec("Связь", "Bluetooth 5.0"),
                ProductSpec("Время работы", "до 40 часов"),
                ProductSpec("Микрофон", "есть"),
                ProductSpec("Зарядка", "USB-C"),
            ),
            description = "JBL Tune 510BT — лёгкие накладные наушники с фирменным звуком JBL Pure Bass " +
                "и до 40 часов автономной работы.",
            imageRes = R.drawable.product_headphones_jbl,
        ),
        Product(
            id = "camera-ezviz-c6n",
            categoryId = CATEGORY_SURVEILLANCE,
            brand = "Ezviz",
            title = "Камера Ezviz C6N поворотная Wi-Fi",
            listTitle = "Ezviz C6N поворотная",
            priceLei = 1240,
            availability = Availability.ON_ORDER,
            stockQuantity = null,
            sku = "10012956",
            specs = listOf(
                ProductSpec("Разрешение", "1080p Full HD"),
                ProductSpec("Связь", "Wi-Fi 2.4 GHz"),
                ProductSpec("Поворот", "горизонталь/вертикаль"),
                ProductSpec("Ночная съёмка", "есть, до 10 м"),
                ProductSpec("Карта памяти", "microSD до 256 GB"),
            ),
            description = "Ezviz C6N — поворотная Wi-Fi камера с детекцией движения и ночной съёмкой, " +
                "подключается через приложение EZVIZ.",
            imageRes = R.drawable.product_camera_ezviz,
        ),
        Product(
            id = "monitor-aoc-24-fhd",
            categoryId = CATEGORY_DESKTOPS,
            brand = "AOC",
            title = "Монитор AOC 24\" Full HD IPS",
            listTitle = "AOC 24\" Full HD IPS",
            priceLei = 2950,
            availability = Availability.IN_STOCK,
            stockQuantity = 4,
            sku = "10012963",
            specs = listOf(
                ProductSpec("Диагональ", "23.8\""),
                ProductSpec("Разрешение", "1920×1080"),
                ProductSpec("Матрица", "IPS"),
                ProductSpec("Частота обновления", "75 Hz"),
                ProductSpec("Порты", "HDMI, VGA"),
            ),
            description = "Монитор AOC с IPS-матрицей и широкими углами обзора — хороший выбор " +
                "для офиса и дома по доступной цене.",
            imageRes = R.drawable.product_monitor_aoc,
        ),
    )

    fun productsByCategory(categoryId: String): List<Product> =
        products.filter { it.categoryId == categoryId }

    fun productById(productId: String): Product? =
        products.firstOrNull { it.id == productId }

    fun categoryById(categoryId: String): Category? =
        categories.firstOrNull { it.id == categoryId }
}
