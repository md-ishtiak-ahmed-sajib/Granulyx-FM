package com.granulyx.fm.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** Changes placement, never the composition identity of the navigation/camera host. */
@Composable internal fun AdaptiveGuideLayout(
    showCoach: Boolean,
    modifier: Modifier = Modifier,
    screen: @Composable () -> Unit,
    coach: @Composable () -> Unit
) {
    Layout(modifier = modifier, content = {
        Box(Modifier.fillMaxSize()) { screen() }
        if (showCoach) Box(Modifier.fillMaxSize()) { coach() }
    }) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val side = showCoach && width >= 600.dp.roundToPx() && height < 600.dp.roundToPx()
        val coachWidth = if (side) (width * .36f).toInt().coerceIn(300.dp.roundToPx(), 420.dp.roundToPx()).coerceAtMost(width / 2) else width
        val coachHeight = if (!showCoach || side) height else
            (height * .42f).toInt().coerceAtLeast(48.dp.roundToPx()).coerceAtMost(minOf(300.dp.roundToPx(), (height - 48.dp.roundToPx()).coerceAtLeast(0)))
        val hostWidth = if (side) width - coachWidth else width
        val hostHeight = if (showCoach && !side) height - coachHeight else height
        val host = children[0].measure(Constraints.fixed(hostWidth, hostHeight))
        val panel = if (showCoach) children[1].measure(Constraints.fixed(coachWidth, coachHeight)) else null
        layout(width, height) {
            host.placeRelative(0, 0)
            panel?.placeRelative(if (side) hostWidth else 0, if (side) 0 else hostHeight)
        }
    }
}
