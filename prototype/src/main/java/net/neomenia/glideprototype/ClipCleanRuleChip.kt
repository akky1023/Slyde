package net.neomenia.glideprototype

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

@Composable
internal fun ClipCleanRuleChip(
    name: String,
    detail: String?,
    removed: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var detailsVisible by remember(onClick != null) { mutableStateOf(false) }
    var pressActive by remember(onClick != null) { mutableStateOf(false) }

    if (onClick != null && !detail.isNullOrEmpty()) {
        LaunchedEffect(interactionSource) {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressActive = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        pressActive = false
                        detailsVisible = false
                    }
                }
            }
        }
        LaunchedEffect(detailsVisible, pressActive) {
            if (detailsVisible && !pressActive) {
                delay(2_500)
                if (!pressActive) detailsVisible = false
            }
        }
    }

    val clickModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClickLabel = stringResource(
                if (removed) R.string.clipclean_move_to_keep else R.string.clipclean_move_to_remove,
            ),
            onLongClickLabel = if (detail.isNullOrEmpty()) null
                else stringResource(R.string.clipclean_long_press_for_details),
            role = Role.Button,
            onClick = onClick,
            onLongClick = if (detail.isNullOrEmpty()) null else ({ detailsVisible = true }),
        )
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(clickModifier)
            .semantics(mergeDescendants = true) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(min = 48.dp),
            shape = CircleShape,
            color = if (removed) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surface,
            contentColor = if (removed) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurface,
            border = if (removed) null else androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline,
            ),
        ) {
            Box(
                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }

        if (onClick != null && detailsVisible && !detail.isNullOrEmpty()) {
            ClipCleanRuleTooltip(detail = detail)
        }
    }
}

@Composable
private fun ClipCleanRuleTooltip(detail: String) {
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    val maximumWidth = with(density) { (windowSize.width.toDp() - 24.dp).coerceAtLeast(24.dp) }
    val maximumHeight = with(density) { (windowSize.height.toDp() - 48.dp).coerceAtLeast(24.dp) }
    val margin = with(density) { 8.dp.roundToPx() }
    val gap = with(density) { 6.dp.roundToPx() }
    val arrowWidth = 16.dp
    val arrowHeight = 8.dp
    val placement = remember { mutableStateOf(ClipCleanTooltipPlacement(above = true, arrowX = 0.dp)) }
    val positionProvider = remember(margin, gap, density) {
        ClipCleanTooltipPositionProvider(margin, gap, density, placement)
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = {},
        properties = PopupProperties(
            focusable = false,
            dismissOnClickOutside = false,
            clippingEnabled = false,
        ),
    ) {
        val tooltipPlacement = placement.value
        Column(
            modifier = Modifier.widthIn(max = maximumWidth),
            horizontalAlignment = Alignment.Start,
        ) {
            if (!tooltipPlacement.above) {
                ClipCleanTooltipArrow(
                    upward = true,
                    modifier = Modifier.absoluteOffset(x = tooltipPlacement.arrowX - arrowWidth / 2),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    width = arrowWidth,
                    height = arrowHeight,
                )
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) {
                Text(
                    text = detail,
                    modifier = Modifier.widthIn(max = maximumWidth).heightIn(max = maximumHeight)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (tooltipPlacement.above) {
                ClipCleanTooltipArrow(
                    upward = false,
                    modifier = Modifier.absoluteOffset(x = tooltipPlacement.arrowX - arrowWidth / 2),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    width = arrowWidth,
                    height = arrowHeight,
                )
            }
        }
    }
}

@Composable
private fun ClipCleanTooltipArrow(
    upward: Boolean,
    modifier: Modifier,
    color: androidx.compose.ui.graphics.Color,
    width: Dp,
    height: Dp,
) {
    androidx.compose.foundation.Canvas(modifier.size(width, height)) {
        val triangle = Path().apply {
            if (upward) {
                moveTo(0f, size.height)
                lineTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
            } else {
                moveTo(0f, 0f)
                lineTo(size.width / 2f, size.height)
                lineTo(size.width, 0f)
            }
            close()
        }
        drawPath(triangle, color)
    }
}

private data class ClipCleanTooltipPlacement(val above: Boolean, val arrowX: Dp)

private class ClipCleanTooltipPositionProvider(
    private val margin: Int,
    private val gap: Int,
    private val density: androidx.compose.ui.unit.Density,
    private val placement: androidx.compose.runtime.MutableState<ClipCleanTooltipPlacement>,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val xMaximum = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(margin, xMaximum)
        val spaceAbove = anchorBounds.top - margin
        val spaceBelow = windowSize.height - anchorBounds.bottom - margin
        val above = popupContentSize.height + gap <= spaceAbove || spaceAbove >= spaceBelow
        val preferredY = if (above) anchorBounds.top - popupContentSize.height - gap
            else anchorBounds.bottom + gap
        val yMaximum = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        val y = preferredY.coerceIn(margin, yMaximum)
        val arrowX = (anchorBounds.center.x - x).coerceIn(margin, popupContentSize.width - margin)
        val next = with(density) { ClipCleanTooltipPlacement(above, arrowX.toDp()) }
        if (placement.value != next) placement.value = next
        return IntOffset(x, y)
    }
}
