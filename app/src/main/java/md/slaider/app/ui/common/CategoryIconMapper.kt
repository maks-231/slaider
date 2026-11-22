package md.slaider.app.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.DrawableRes
import md.slaider.app.R
import md.slaider.app.data.model.CategoryIcon

fun CategoryIcon.toImageVector(): ImageVector = when (this) {
    CategoryIcon.LAPTOPS -> Icons.Outlined.Laptop
    CategoryIcon.DESKTOPS -> Icons.Outlined.DesktopWindows
    CategoryIcon.NETWORKING -> Icons.Outlined.Router
    CategoryIcon.APPLIANCES -> Icons.Outlined.Kitchen
    CategoryIcon.SURVEILLANCE -> Icons.Outlined.Videocam
    CategoryIcon.AUDIO -> Icons.Outlined.Headphones
    CategoryIcon.COMPONENTS -> Icons.Outlined.Memory
    CategoryIcon.ACCESSORIES -> Icons.Outlined.Cable
    CategoryIcon.PERIPHERALS -> Icons.Outlined.Mouse
    CategoryIcon.OFFICE -> Icons.Outlined.Print
    CategoryIcon.GADGETS -> Icons.Outlined.Watch
    CategoryIcon.PHONES -> Icons.Outlined.Smartphone
    CategoryIcon.TVS -> Icons.Outlined.Tv
}

@DrawableRes
fun CategoryIcon.toIllustrationRes(): Int = when (this) {
    CategoryIcon.LAPTOPS -> R.drawable.cat_laptops
    CategoryIcon.DESKTOPS -> R.drawable.cat_desktops
    CategoryIcon.NETWORKING -> R.drawable.cat_networking
    CategoryIcon.APPLIANCES -> R.drawable.cat_appliances
    CategoryIcon.SURVEILLANCE -> R.drawable.cat_surveillance
    CategoryIcon.AUDIO -> R.drawable.cat_audio
    CategoryIcon.COMPONENTS -> R.drawable.cat_components
    CategoryIcon.ACCESSORIES -> R.drawable.cat_accessories
    CategoryIcon.PERIPHERALS -> R.drawable.cat_peripherals
    CategoryIcon.OFFICE -> R.drawable.cat_office
    CategoryIcon.GADGETS -> R.drawable.cat_gadgets
    CategoryIcon.PHONES -> R.drawable.cat_phones
    CategoryIcon.TVS -> R.drawable.cat_tvs
}
