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
