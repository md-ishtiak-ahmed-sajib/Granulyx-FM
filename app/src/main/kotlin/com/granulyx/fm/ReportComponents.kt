package com.granulyx.fm

import android.os.Bundle
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.granulyx.fm.data.UserSettings
import com.granulyx.fm.guide.*
import com.granulyx.fm.model.*
import com.granulyx.fm.ui.LocalResearchUiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.*
import kotlin.math.*

internal fun number(value: Double?, decimals: Int = 2) = value?.let { String.format(Locale.US, "%.${decimals}f", it) } ?: "Unknown"
@Composable internal fun ReportImage(path: String) {
    val image by com.granulyx.fm.ui.rememberDisplayImage(path)
    when (val current = image) {
        is com.granulyx.fm.ui.DisplayImageState.Ready -> Image(current.bitmap.asImageBitmap(), "Accepted and excluded particle outlines on rectified specimen", Modifier.fillMaxWidth().heightIn(max = 320.dp))
        com.granulyx.fm.ui.DisplayImageState.Loading -> Text(stringResource(R.string.ui_image_loading), Modifier.fillMaxWidth().heightIn(min = 200.dp))
        com.granulyx.fm.ui.DisplayImageState.Unavailable -> Text(stringResource(R.string.ui_image_unavailable))
    }
}
@Composable internal fun SieveTable(r: AnalysisResult) {
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row { listOf("Sieve mm", "Mass kg", "Retained %", "Cumulative retained %", "Passing %").forEachIndexed { index, text -> Text(text, Modifier.width(124.dp).padding(8.dp), style = MaterialTheme.typography.labelLarge, textAlign = if(index == 0) TextAlign.Start else TextAlign.End) } }
        r.sieves.forEach { row -> Row { listOf(row.apertureUm?.let { number(it / 1000.0) } ?: "Pan", number(row.estimatedMassKg, 5), number(row.percentRetained), number(row.cumulativePercentRetained), number(row.percentPassing)).forEachIndexed { index, text -> Text(text, Modifier.width(124.dp).padding(8.dp), textAlign = if(index == 0) TextAlign.Start else TextAlign.End, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")) } } }
    }
}
@Composable internal fun GradationChart(reports: List<AnalysisResult>) = SieveCurves(reports.map { it.sampleId to it.sieves })
@Composable internal fun SieveCurves(series: List<Pair<String,List<SieveResult>>>) {
    val roles = LocalResearchUiColors.current
    val colors = listOf(roles.chartEstimate, roles.chartComparison)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val apertures = remember(series) { series.flatMap { it.second.mapNotNull { row -> row.apertureUm?.toDouble() } }.distinct().sorted() }
    val minimum = ln(apertures.minOrNull() ?: 1.0); val maximum = ln(apertures.maxOrNull() ?: 2.0)
    Text("Percent passing (%)", style = MaterialTheme.typography.labelLarge)
    Canvas(Modifier.fillMaxWidth().height(230.dp).semantics { contentDescription = "Estimated percent passing chart with logarithmic sieve aperture in millimetres. Exact values and unknown fractions are available in the accompanying table." }) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = ink.toArgb(); textSize = 12.sp.toPx() }
        val left = max(42.dp.toPx(), paint.measureText("100") + 10.dp.toPx()); val bottom = size.height - max(36.dp.toPx(), paint.fontSpacing + 12.dp.toPx())
        val width = (size.width - left - 24.dp.toPx()).coerceAtLeast(1f); val height = bottom - 16.dp.toPx()
        fun label(value: String, x: Float, y: Float) { drawContext.canvas.nativeCanvas.drawText(value, x, y, paint) }
        for (i in 0..4) {
            val y = bottom - height * i / 4
            drawLine(grid, Offset(left, y), Offset(left + width, y), 1f)
            label("${i*25}", 2.dp.toPx(), y + 4.dp.toPx())
        }
        val tickLabels = apertures.map { aperture ->
            val x = left + ((ln(aperture) - minimum) / max(maximum - minimum, .001) * width).toFloat()
            val text = number(aperture/1000, if (aperture % 1000 == 0.0) 0 else 2)
            text to (x - paint.measureText(text)/2).coerceIn(left, (size.width - paint.measureText(text)).coerceAtLeast(left))
        }
        var labelEnd = Float.NEGATIVE_INFINITY
        tickLabels.forEachIndexed { index, (text, x) ->
            val end = x + paint.measureText(text)
            val beforeLast = index == tickLabels.lastIndex || end + 4.dp.toPx() <= tickLabels.last().second
            if (index == 0 || index == tickLabels.lastIndex || (x >= labelEnd + 4.dp.toPx() && beforeLast)) {
                label(text, x, bottom + paint.fontSpacing)
                labelEnd = end
            }
        }
        series.forEachIndexed { index, r ->
            val points = r.second.filter { it.apertureUm != null && it.percentPassing != null }.sortedBy { it.apertureUm }.map { row -> Offset(left + ((ln(row.apertureUm!!.toDouble()) - minimum) / max(maximum-minimum, .001) * width).toFloat(), bottom - (row.percentPassing!! / 100 * height).toFloat()) }
            points.zipWithNext().forEach { (a, b) -> drawLine(colors[index % colors.size], a, b, 3.dp.toPx(), pathEffect = if(index == 0) null else PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))) }
            points.forEach { if(index == 0) drawCircle(colors[index % colors.size], 4.dp.toPx(), it) else drawRect(colors[index % colors.size], it - Offset(4.dp.toPx(),4.dp.toPx()), androidx.compose.ui.geometry.Size(8.dp.toPx(),8.dp.toPx())) }
        }
    }
    Text("Sieve aperture (mm) · logarithmic scale", style = MaterialTheme.typography.labelLarge)
    series.forEachIndexed { index, r -> Text("${if (index == 0) "Solid line / circles" else "Dashed line / squares"}: ${r.first}", style = MaterialTheme.typography.bodyMedium) }
}
