package md.slaider.app.data.model

enum class CategoryIcon {
    LAPTOPS,
    DESKTOPS,
    NETWORKING,
    APPLIANCES,
    SURVEILLANCE,
    AUDIO,
}

data class Category(
    val id: String,
    val title: String,
    val icon: CategoryIcon,
)
