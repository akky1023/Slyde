package net.neomenia.glideprototype

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp as lerpInt

internal data class ClipCleanParameter(val name: String, val detail: String?, val removed: Boolean)

private data class ChipMove(val index: Int, val name: String, val destinationRemoved: Boolean)

private val chipEasing = Easing { t -> t * t * (3f - 2f * t) }

@Composable
internal fun ClipCleanParameterGroups(
    removeTitle: String,
    keepTitle: String,
    emptyLabel: String,
    parameters: List<ClipCleanParameter>,
    onToggle: (index: Int, remove: Boolean) -> Boolean,
) {
    var move by remember { mutableStateOf<ChipMove?>(null) }
    val currentMove = move?.takeIf {
        val parameter = parameters.getOrNull(it.index)
        parameter != null && parameter.name == it.name && parameter.removed == it.destinationRemoved
    }
    val progress = remember(currentMove) { Animatable(0f) }
    val sourceStyle by remember(progress) { derivedStateOf { progress.value < 2f } }
    LaunchedEffect(move, currentMove) {
        if (currentMove != null) {
            progress.animateTo(1f, tween(75, easing = chipEasing))
            progress.animateTo(2f, tween(130, easing = chipEasing))
            progress.animateTo(3f, tween(80, easing = chipEasing))
        }
        move = null
    }

    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Heading(removeTitle)
            Description(emptyLabel)
            Heading(keepTitle)
            Description(emptyLabel)
            parameters.forEachIndexed { index, parameter ->
                key(parameter.name, index) {
                    val removed = if (currentMove?.index == index && sourceStyle) {
                        !currentMove.destinationRemoved
                    } else {
                        parameter.removed
                    }
                    ClipCleanRuleChip(
                        parameter.name, parameter.detail, removed,
                        onClick = if (currentMove != null) null else ({
                            if (move == null && onToggle(index, !parameter.removed)) {
                                move = ChipMove(index, parameter.name, !parameter.removed)
                            }
                        }),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width)) }
        val sizes = placeables.map { IntSize(it.width, it.height) }
        val gap = 6.dp.roundToPx()
        val headingGap = 4.dp.roundToPx()
        val settled = arrangeChips(parameters, sizes, width, gap, headingGap, null)
        val animation = currentMove?.let {
            // Keep both slots reserved until the moving chip reaches its destination.
            ChipAnimation(
                before = arrangeChips(parameters, sizes, width, gap, headingGap, it),
                gap = arrangeChips(parameters, sizes, width, gap, headingGap, it, reserveDestination = true),
                after = settled,
                moveIndex = it.index + HeadingAndEmptyCount,
            )
        }
        val height = when {
            animation == null -> settled.height
            animation.before.height == animation.gap.height && animation.gap.height == settled.height -> settled.height
            else -> animation.height(progress.value)
        }
        layout(width, constraints.constrainHeight(height)) {
            val step = if (animation == null) 0f else progress.value
            placeables.forEachIndexed { index, placeable ->
                val offset = if (animation == null) settled.positions[index] else animation.position(index, step)
                if (offset != null) {
                    placeable.placeRelative(offset, zIndex = if (index == animation?.moveIndex) 1f else 0f)
                }
            }
        }
    }
}

private const val HeadingAndEmptyCount = 4

private data class ChipArrangement(
    val positions: List<IntOffset?>,
    val height: Int,
    val destination: IntOffset? = null,
)

private fun arrangeChips(
    parameters: List<ClipCleanParameter>,
    sizes: List<IntSize>,
    width: Int,
    gap: Int,
    headingGap: Int,
    move: ChipMove?,
    reserveDestination: Boolean = false,
): ChipArrangement {
    val positions = MutableList<IntOffset?>(sizes.size) { null }
    var destination: IntOffset? = null
    var y = 0
    for (group in 0..1) {
        val removed = group == 0
        val heading = group * 2
        positions[heading] = IntOffset(0, y)
        y += sizes[heading].height + headingGap
        var x = 0
        var rowHeight = 0
        parameters.forEachIndexed { index, parameter ->
            val moving = index == move?.index
            val destinationSlot = reserveDestination && moving && removed == move?.destinationRemoved
            val belongs = if (moving) removed != move?.destinationRemoved else parameter.removed == removed
            if (belongs || destinationSlot) {
                val child = index + HeadingAndEmptyCount
                val size = sizes[child]
                if (x > 0 && x + size.width > width) {
                    x = 0
                    y += rowHeight
                    rowHeight = 0
                }
                val offset = IntOffset(x, y)
                if (destinationSlot) destination = offset else positions[child] = offset
                x += size.width + gap
                rowHeight = maxOf(rowHeight, size.height)
            }
        }
        if (rowHeight == 0) {
            val empty = heading + 1
            positions[empty] = IntOffset(0, y)
            rowHeight = sizes[empty].height
        }
        y += rowHeight
    }
    return ChipArrangement(positions, y, destination)
}

private data class ChipAnimation(
    val before: ChipArrangement,
    val gap: ChipArrangement,
    val after: ChipArrangement,
    val moveIndex: Int,
) {
    fun position(index: Int, step: Float): IntOffset? {
        val insideGap = gap.positions[index]
        if (index == moveIndex) {
            val source = checkNotNull(insideGap)
            val destination = checkNotNull(gap.destination)
            return when {
                step < 1f -> lerp(checkNotNull(before.positions[index]), source, step)
                step < 2f -> lerp(source, destination, step - 1f)
                else -> lerp(destination, checkNotNull(after.positions[index]), step - 2f)
            }
        }
        return when {
            step == 0f -> before.positions[index]
            step < 1f -> insideGap?.let { lerp(before.positions[index] ?: it, it, step) }
            step < 2f -> insideGap
            else -> after.positions[index]?.let { lerp(insideGap ?: it, it, step - 2f) }
        }
    }

    fun height(step: Float): Int = when {
        step < 1f -> lerpInt(before.height, gap.height, step)
        step < 2f -> gap.height
        else -> lerpInt(gap.height, after.height, step - 2f)
    }
}
