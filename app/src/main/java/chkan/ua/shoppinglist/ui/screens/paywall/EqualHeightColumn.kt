package chkan.ua.shoppinglist.ui.screens.paywall

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp

/**
 * Column, в которой все дети получают одинаковую высоту — высоту самого высокого из них.
 * Нужна, чтобы карточки тарифов оставались одного размера, даже если в длинной локали одна из них вырастает.
 */
@Composable
fun EqualHeightColumn(
    spacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(constraints.minWidth, constraints.minHeight) {}

        val childConstraints = constraints.copy(minHeight = 0)
        // intrinsics: measurable нельзя измерить дважды
        val maxHeight = measurables.maxOf { it.maxIntrinsicHeight(constraints.maxWidth) }
        val fixed = childConstraints.copy(minHeight = maxHeight, maxHeight = maxHeight)
        val placeables = measurables.map { it.measure(fixed) }

        val gap = spacing.roundToPx()
        val totalHeight = placeables.sumOf { it.height } + gap * (placeables.size - 1)
        layout(constraints.maxWidth, totalHeight) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height + gap
            }
        }
    }
}
