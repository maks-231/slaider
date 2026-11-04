package md.slaider.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ImageNotSupported
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import md.slaider.app.ui.theme.SlaiderSurfaceMuted
import md.slaider.app.ui.theme.SlaiderTextSecondary

/**
 * Many real scraped products have no actual uploaded photo — the site still
 * emits a predictable image URL for them that 404s. Shows a neutral
 * placeholder instead of a broken/empty image in that case.
 */
@Composable
fun ProductImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    SubcomposeAsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
    ) {
        val state = painter.state
        if (model == null || state is AsyncImagePainter.State.Error) {
            Box(
                modifier = Modifier.fillMaxSize().background(SlaiderSurfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ImageNotSupported,
                    contentDescription = null,
                    tint = SlaiderTextSecondary,
                )
            }
        } else {
            SubcomposeAsyncImageContent()
        }
    }
}
