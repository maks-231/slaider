package md.slaider.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class CategoryDto(
    val id: String,
    val title: String,
    val icon: String,
)
