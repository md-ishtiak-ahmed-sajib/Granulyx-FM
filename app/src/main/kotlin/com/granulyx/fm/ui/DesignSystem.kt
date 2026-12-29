package com.granulyx.fm.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalReduceTransparency = staticCompositionLocalOf { false }
internal val YellowLightScheme = lightColorScheme(
    primary = Color(0xFF171813), onPrimary = Color.White,
    primaryContainer = Color(0xFFF4F78B), onPrimaryContainer = Color(0xFF171813),
    secondary = Color(0xFF256B51), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F1E5), onSecondaryContainer = Color(0xFF164A36),
    tertiary = Color(0xFF715090), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEEDDFA), onTertiaryContainer = Color(0xFF39254C),
    background = Color(0xFFF4F78B), onBackground = Color(0xFF1C1C1A),
    surface = Color.White, onSurface = Color(0xFF1C1C1A),
    surfaceVariant = Color(0xFFEBEDD6), onSurfaceVariant = Color(0xFF525648),
    surfaceTint = Color(0xFF171813),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFBFCE9),
    surfaceContainer = Color(0xFFF1F4D9), surfaceContainerHigh = Color(0xFFE9EDC8), surfaceContainerHighest = Color(0xFFE1E6B8),
    surfaceBright = Color.White, surfaceDim = Color(0xFFE1E6B8),
    outline = Color(0xFF727860), outlineVariant = Color(0xFFD6DBB9),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002)
)
internal val YellowDarkScheme = darkColorScheme(
    primary = Color(0xFFF4F78B), onPrimary = Color(0xFF282C07),
    primaryContainer = Color(0xFF454918), onPrimaryContainer = Color(0xFFF7F9B8),
    secondary = Color(0xFF8FDABB), onSecondary = Color(0xFF003824),
    secondaryContainer = Color(0xFF214D3A), onSecondaryContainer = Color(0xFFB8F0D4),
    tertiary = Color(0xFFD5B7ED), onTertiary = Color(0xFF3E2459),
    tertiaryContainer = Color(0xFF543770), onTertiaryContainer = Color(0xFFEEDDFA),
    background = Color(0xFF121310), onBackground = Color(0xFFF2F1EB),
    surface = Color(0xFF1C1D1A), onSurface = Color(0xFFF2F1EB),
    surfaceVariant = Color(0xFF33352D), onSurfaceVariant = Color(0xFFC6C1B7),
    surfaceTint = Color(0xFFF4F78B),
    surfaceContainerLowest = Color(0xFF0E0F0C), surfaceContainerLow = Color(0xFF191A16),
    surfaceContainer = Color(0xFF1C1D1A), surfaceContainerHigh = Color(0xFF262822), surfaceContainerHighest = Color(0xFF31332C),
    surfaceBright = Color(0xFF373A30), surfaceDim = Color(0xFF121310),
    outline = Color(0xFF969889), outlineVariant = Color(0xFF3C3E35),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6)
)

/** Presentation roles only. Diagnostic pixels and scientific values are unchanged. */
@Immutable data class ResearchUiColors(
    val action: Color, val onAction: Color,
    val chartEstimate: Color, val chartComparison: Color,
    val success: Color, val successContainer: Color, val onSuccessContainer: Color,
    val warningContainer: Color, val onWarningContainer: Color
)
internal val YellowLightRoles = ResearchUiColors(action = Color(0xFF171813), onAction = Color(0xFFF7F9A1),
    chartEstimate = Color(0xFF256B51), chartComparison = Color(0xFF715090),
    success = Color(0xFF206A44), successContainer = Color(0xFFE2F3E7), onSuccessContainer = Color(0xFF155233),
    warningContainer = Color(0xFFFFEAC2), onWarningContainer = Color(0xFF604500))
internal val YellowDarkRoles = ResearchUiColors(action = Color(0xFFF4F78B), onAction = Color(0xFF171813),
    chartEstimate = Color(0xFF8FDABB), chartComparison = Color(0xFFD5B7ED),
    success = Color(0xFF91D5AE), successContainer = Color(0xFF173A28), onSuccessContainer = Color(0xFFADE8C7),
    warningContainer = Color(0xFF433516), onWarningContainer = Color(0xFFFFDFA3))
val LocalResearchUiColors = staticCompositionLocalOf { YellowLightRoles }
@Composable fun PremiumTheme(dark: Boolean, reducedMotion: Boolean = false, reducedTransparency: Boolean = false, content: @Composable () -> Unit) {
    val typography = remember { val base = Typography(); base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
        labelLarge = base.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp)
    ) }
    val shapes = remember { Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp)) }
    CompositionLocalProvider(LocalReduceMotion provides reducedMotion, LocalReduceTransparency provides reducedTransparency,
        LocalResearchUiColors provides if (dark) YellowDarkRoles else YellowLightRoles) {
        MaterialTheme(colorScheme = if (dark) YellowDarkScheme else YellowLightScheme, typography = typography,
            shapes = shapes, content = content)
    }
}
@Composable fun PremiumPanel(modifier: Modifier = Modifier, glass: Boolean = false, animateExpansion: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val frost = glass && !LocalReduceTransparency.current
    val fill = remember(frost, colors) { if (frost) Brush.linearGradient(listOf(colors.primaryContainer, colors.surface, colors.surface)) else null }
    val background = if (fill != null) Modifier.background(fill, shape) else Modifier.background(colors.surface, shape)
    val expansion = if (animateExpansion && !LocalReduceMotion.current) Modifier.animateContentSize(tween(180)) else Modifier
    Column(modifier.fillMaxWidth().then(background).border(1.dp, colors.outlineVariant, shape)
        .then(expansion).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable fun PrimaryAction(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding, content: @Composable RowScope.() -> Unit) {
    val roles = LocalResearchUiColors.current
    Button(onClick, modifier.heightIn(min = 48.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = roles.action, contentColor = roles.onAction),
        border = if (enabled) androidx.compose.foundation.BorderStroke(1.dp, roles.action) else null,
        contentPadding = contentPadding, content = content)
}

enum class ResearchStatus { SUCCESS, WARNING, ERROR, UNKNOWN }
@Composable fun StatusRow(message: String, modifier: Modifier = Modifier, status: ResearchStatus = ResearchStatus.UNKNOWN) {
    val scheme = MaterialTheme.colorScheme
    val roles = LocalResearchUiColors.current
    val (container, ink, icon) = when (status) {
        ResearchStatus.SUCCESS -> Triple(roles.successContainer, roles.onSuccessContainer, Icons.Default.CheckCircle)
        ResearchStatus.WARNING -> Triple(roles.warningContainer, roles.onWarningContainer, Icons.Default.Warning)
        ResearchStatus.ERROR -> Triple(scheme.errorContainer, scheme.onErrorContainer, Icons.Default.Close)
        ResearchStatus.UNKNOWN -> Triple(scheme.surfaceContainerHigh, scheme.onSurface, Icons.Default.Info)
    }
    Row(modifier.fillMaxWidth().background(container, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp))
        Text(message, color = ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable fun EvidenceRow(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth < 340.dp || LocalDensity.current.fontScale > 1.5f) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
        } else Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Text(label, Modifier.weight(.42f), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Text(value, Modifier.weight(.58f), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
@Composable fun SectionTitle(title: String, subtitle: String? = null) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    subtitle?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}
