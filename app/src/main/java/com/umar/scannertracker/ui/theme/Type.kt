package com.umar.scannertracker.ui.theme

import androidx.compose.material3.Typography as MaterialTypography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.umar.scannertracker.R

val HarmonyOSFontFamily = FontFamily(
    Font(R.font.harmonyos_sans_thin, FontWeight.Thin),
    Font(R.font.harmonyos_sans_light, FontWeight.Light),
    Font(R.font.harmonyos_sans_regular, FontWeight.Normal),
    Font(R.font.harmonyos_sans_medium, FontWeight.Medium),
    Font(R.font.harmonyos_sans_semibold, FontWeight.SemiBold),
    Font(R.font.harmonyos_sans_bold, FontWeight.Bold),
    Font(R.font.harmonyos_sans_black, FontWeight.Black)
)

private fun TextStyle.withHarmonyOSFont() = copy(fontFamily = HarmonyOSFontFamily)

private val defaultTypography = MaterialTypography()

val Typography = MaterialTypography(

    displayLarge = defaultTypography.displayLarge.withHarmonyOSFont(),
    displayMedium = defaultTypography.displayMedium.withHarmonyOSFont(),
    displaySmall = defaultTypography.displaySmall.withHarmonyOSFont(),
    headlineLarge = defaultTypography.headlineLarge.withHarmonyOSFont(),
    headlineMedium = defaultTypography.headlineMedium.withHarmonyOSFont(),
    headlineSmall = defaultTypography.headlineSmall.withHarmonyOSFont(),
    titleLarge = defaultTypography.titleLarge.withHarmonyOSFont(),
    titleMedium = defaultTypography.titleMedium.withHarmonyOSFont(),
    titleSmall = defaultTypography.titleSmall.withHarmonyOSFont(),
    bodyLarge = defaultTypography.bodyLarge.copy(
        fontFamily = HarmonyOSFontFamily,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = defaultTypography.bodyMedium.withHarmonyOSFont(),
    bodySmall = defaultTypography.bodySmall.withHarmonyOSFont(),
    labelLarge = defaultTypography.labelLarge.withHarmonyOSFont(),
    labelMedium = defaultTypography.labelMedium.withHarmonyOSFont(),
    labelSmall = defaultTypography.labelSmall.withHarmonyOSFont()
)
