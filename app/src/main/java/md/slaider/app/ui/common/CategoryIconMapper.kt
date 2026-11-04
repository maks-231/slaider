package md.slaider.app.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import md.slaider.app.data.model.CategoryIcon

fun CategoryIcon.toImageVector(): ImageVector = when (this) {
    CategoryIcon.LAPTOPS -> Icons.Outlined.Laptop
    CategoryIcon.DESKTOPS -> Icons.Outlined.DesktopWindows
    CategoryIcon.NETWORKING -> Icons.Outlined.Router
    CategoryIcon.APPLIANCES -> Icons.Outlined.Kitchen
    CategoryIcon.SURVEILLANCE -> Icons.Outlined.Videocam
    CategoryIcon.AUDIO -> Icons.Outlined.Headphones
}
