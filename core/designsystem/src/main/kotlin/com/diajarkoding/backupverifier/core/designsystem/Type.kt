package com.diajarkoding.backupverifier.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Font sistem (Roboto) — tanpa file font tambahan, menjaga APK <= 5 MB.
private val Sans = FontFamily.Default

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double) = TextStyle(
    fontFamily = Sans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp,
)

val BvTypography = Typography(
    displayLarge = style(57, 64, FontWeight.Normal, -0.25),
    displayMedium = style(45, 52, FontWeight.Normal, 0.0),
    displaySmall = style(36, 44, FontWeight.Normal, 0.0),
    headlineLarge = style(32, 40, FontWeight.Normal, 0.0),
    headlineMedium = style(28, 36, FontWeight.Normal, 0.0),
    headlineSmall = style(24, 32, FontWeight.Normal, 0.0),
    titleLarge = style(22, 28, FontWeight.Normal, 0.0),
    titleMedium = style(16, 24, FontWeight.Medium, 0.15),
    titleSmall = style(14, 20, FontWeight.Medium, 0.1),
    bodyLarge = style(16, 24, FontWeight.Normal, 0.5),
    bodyMedium = style(14, 20, FontWeight.Normal, 0.25),
    bodySmall = style(12, 16, FontWeight.Normal, 0.4),
    labelLarge = style(14, 20, FontWeight.Medium, 0.1),
    labelMedium = style(12, 16, FontWeight.Medium, 0.5),
    labelSmall = style(11, 16, FontWeight.Medium, 0.5),
)

/** Angka tabular untuk ukuran (MB/GB), jumlah file, persen, kecepatan, waktu. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Hash SHA-256 / BVP1 & path teknis. */
val HashTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.sp,
)
