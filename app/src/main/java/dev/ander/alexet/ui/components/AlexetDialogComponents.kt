package dev.ander.alexet.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ander.alexet.ui.theme.AlexetDesignTokens

/** Position of an item inside a Material 3 Expressive segmented card group. */
enum class GroupedItemPosition {
    SOLO,
    TOP,
    MIDDLE,
    BOTTOM,
}

/** Resolves the [GroupedItemPosition] for item [index] in a group of [count] items. */
fun groupedItemPosition(index: Int, count: Int): GroupedItemPosition = when {
    count <= 1 -> GroupedItemPosition.SOLO
    index <= 0 -> GroupedItemPosition.TOP
    index >= count - 1 -> GroupedItemPosition.BOTTOM
    else -> GroupedItemPosition.MIDDLE
}

/**
 * Returns the Material 3 Expressive grouped-card shape with large outer corners
 * and tighter inner corners between adjacent cards in the same section.
 */
fun groupedItemShape(
    position: GroupedItemPosition,
    outerRadius: Dp = AlexetDesignTokens.GroupOuterCorner,
    innerRadius: Dp = AlexetDesignTokens.GroupInnerCorner,
): RoundedCornerShape = when (position) {
    GroupedItemPosition.SOLO -> RoundedCornerShape(outerRadius)
    GroupedItemPosition.TOP -> RoundedCornerShape(
        topStart = outerRadius,
        topEnd = outerRadius,
        bottomStart = innerRadius,
        bottomEnd = innerRadius,
    )
    GroupedItemPosition.MIDDLE -> RoundedCornerShape(innerRadius)
    GroupedItemPosition.BOTTOM -> RoundedCornerShape(
        topStart = innerRadius,
        topEnd = innerRadius,
        bottomStart = outerRadius,
        bottomEnd = outerRadius,
    )
}

/**
 * Borderless tonal Material 3 Expressive card designed for stacked grouped lists
 * in Settings and Dialogs (pair adjacent items with a 2.dp vertical gap).
 */
@Composable
fun ExpressiveGroupCard(
    position: GroupedItemPosition,
    highlighted: Boolean = false,
    isDestructive: Boolean = false,
    containerColor: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outerRadius: Dp = AlexetDesignTokens.GroupOuterCorner,
    innerRadius: Dp = AlexetDesignTokens.GroupInnerCorner,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val resolvedColor = when {
        containerColor != Color.Unspecified -> containerColor
        isDestructive -> colors.errorContainer.copy(alpha = 0.45f)
        highlighted -> colors.primaryContainer.copy(alpha = 0.45f)
        else -> colors.surfaceContainerLow
    }
    val shape = groupedItemShape(
        position = position,
        outerRadius = outerRadius,
        innerRadius = innerRadius,
    )
    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            color = resolvedColor,
            contentColor = colors.onSurface,
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    } else {
        Surface(
            shape = shape,
            color = resolvedColor,
            contentColor = colors.onSurface,
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/** Ultra-subtle hairline divider for grouped rows inside dialogs and sheets. */
@Composable
fun ExpressiveDialogDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
    )
}

/** Circular tonal icon badge used across Alexet dialogs and settings cards. */
@Composable
fun DialogIconBadge(
    icon: ImageVector,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        !enabled -> colors.surfaceContainerHighest.copy(alpha = 0.55f)
        isDestructive -> colors.errorContainer
        highlighted -> colors.primaryContainer
        else -> colors.secondaryContainer
    }
    val tint = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        isDestructive -> colors.onErrorContainer
        highlighted -> colors.onPrimaryContainer
        else -> colors.onSecondaryContainer
    }
    Surface(
        shape = CircleShape,
        color = container,
        modifier = modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Borderless tonal M3 Expressive card grouping options or text inside a dialog. */
@Composable
fun DialogCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    isDestructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val bg = when {
        isDestructive -> colors.errorContainer.copy(alpha = 0.45f)
        highlighted -> colors.primaryContainer.copy(alpha = 0.45f)
        else -> colors.surfaceContainerLow
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        contentColor = colors.onSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** Ultra-subtle divider separating rows inside a [DialogCard]. */
@Composable
fun DialogCardDivider() {
    ExpressiveDialogDivider()
}

/** Accent section label above a [DialogCard] or [ExpressiveGroupCard] group. */
@Composable
fun DialogSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
    )
}

/** Clickable action row inside a [DialogCard]: circular icon badge, title, optional subtitle, chevron. */
@Composable
fun DialogActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    highlighted: Boolean = false,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        DialogIconBadge(
            icon = icon,
            highlighted = highlighted,
            enabled = enabled,
            isDestructive = isDestructive,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = when {
                    !enabled -> colors.onSurface.copy(alpha = 0.38f)
                    isDestructive -> colors.error
                    else -> colors.onSurface
                },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.6f),
                    lineHeight = 18.sp,
                )
            }
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Toggle card with icon badge, title and Switch on top, and full-width description underneath. */
@Composable
fun DialogToggleCard(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = checked && enabled
    val colors = MaterialTheme.colorScheme
    DialogCard(highlighted = active, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                DialogIconBadge(
                    icon = icon,
                    highlighted = active,
                    enabled = enabled,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.6f),
                lineHeight = 18.sp,
            )
        }
    }
}

/** Radio option row inside a [DialogCard]. */
@Composable
fun DialogRadioRow(
    selected: Boolean,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            DialogIconBadge(
                icon = icon,
                highlighted = selected && enabled,
                enabled = enabled,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> colors.onSurface.copy(alpha = 0.38f)
                    selected -> colors.primary
                    else -> colors.onSurface
                },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.6f),
                    lineHeight = 18.sp,
                )
            }
        }
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
        )
    }
}

/** Checkbox option row inside a [DialogCard], with optional full-width description underneath. */
@Composable
fun DialogCheckRow(
    checked: Boolean,
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = enabled, role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) {
                DialogIconBadge(
                    icon = icon,
                    highlighted = checked && enabled,
                    enabled = enabled,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
                modifier = Modifier.weight(1f),
            )
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        }
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.6f),
                lineHeight = 18.sp,
            )
        }
    }
}

/** Tonal body card for simple informational / confirmation dialogs. */
@Composable
fun DialogMessageCard(
    text: String,
    highlighted: Boolean = false,
    isDestructive: Boolean = false,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    DialogCard(
        highlighted = highlighted,
        isDestructive = isDestructive,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}
