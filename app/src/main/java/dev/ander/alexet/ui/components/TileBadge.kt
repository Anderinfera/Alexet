package dev.ander.alexet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ander.alexet.R
import dev.ander.alexet.ui.theme.tabular

private val VideoPillScrim = Color.Black.copy(alpha = 0.62f)

private val VideoDurationTextStyle = TextStyle(
    fontSize = 11.sp,
    lineHeight = 14.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.1.sp,
    fontFeatureSettings = "tnum",
)

/**
 * A small round indicator on a folder or file tile. Material You tonal colours on a solid
 * container keep it readable on any photo (the bare white icons got lost on bright ones).
 */
@Composable
fun TileBadge(
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(15.dp),
        )
    }
}

/** Hidden file or folder. */
@Composable
fun HiddenBadge(modifier: Modifier = Modifier) = TileBadge(
    icon = Icons.Rounded.VisibilityOff,
    container = MaterialTheme.colorScheme.secondaryContainer,
    content = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier = modifier,
)

/** Folder in the name mixer. */
@Composable
fun NameMixerBadge(modifier: Modifier = Modifier) = TileBadge(
    icon = Icons.Rounded.Shuffle,
    container = MaterialTheme.colorScheme.tertiaryContainer,
    content = MaterialTheme.colorScheme.onTertiaryContainer,
    modifier = modifier,
    contentDescription = stringResource(R.string.anonymous_folder),
)

/** Favorite file. */
@Composable
fun FavoriteBadge(modifier: Modifier = Modifier) = TileBadge(
    icon = Icons.Rounded.Star,
    container = MaterialTheme.colorScheme.tertiary,
    content = MaterialTheme.colorScheme.onTertiary,
    modifier = modifier,
)

/** Video file. */
@Composable
fun VideoBadge(modifier: Modifier = Modifier) = TileBadge(
    icon = Icons.Rounded.PlayArrow,
    container = MaterialTheme.colorScheme.primary,
    content = MaterialTheme.colorScheme.onPrimary,
    modifier = modifier,
)

/**
 * Google Photos-style unified video indicator pill: compact dark translucent circle/pill
 * with crisp white play icon and optional tabular duration text.
 */
@Composable
fun VideoDurationPill(
    durationText: String?,
    modifier: Modifier = Modifier,
) {
    if (durationText == null) {
        Box(
            modifier = modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(VideoPillScrim),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
        return
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(VideoPillScrim)
            .padding(start = 5.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = durationText,
            style = VideoDurationTextStyle,
            color = Color.White,
            maxLines = 1,
        )
    }
}

/** File or folder still downloading, with how far it got when that is known. */
@Composable
fun DownloadBadge(modifier: Modifier = Modifier, percent: Int? = null) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    if (percent == null) {
        TileBadge(
            icon = Icons.Rounded.FileDownload,
            container = container,
            content = content,
            modifier = modifier,
            contentDescription = stringResource(R.string.downloading),
        )
        return
    }
    Row(
        modifier = modifier
            .height(24.dp)
            .clip(CircleShape)
            .background(container)
            .padding(start = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.FileDownload,
            contentDescription = stringResource(R.string.downloading),
            tint = content,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = content,
            maxLines = 1,
        )
    }
}
