package com.diajarkoding.backupverifier.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// AUTO-GENERATED dari tokens.py — jangan edit manual; ubah tokens.py lalu jalankan ulang gen_ds.py.
// Primary: Trust Teal / Deep Cyan-Slate. Tidak ada warna ungu bawaan Material 3.

// ---------- Light ----------
val LightPrimary = Color(0xFF00687A)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFB3EBF7)
val LightOnPrimaryContainer = Color(0xFF001F26)
val LightSecondary = Color(0xFF4A6268)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFCDE7ED)
val LightOnSecondaryContainer = Color(0xFF051F24)
val LightTertiary = Color(0xFF48607B)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFD0E4FF)
val LightOnTertiaryContainer = Color(0xFF011D34)
val LightError = Color(0xFFB42318)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD5)
val LightOnErrorContainer = Color(0xFF410001)
val LightBackground = Color(0xFFF5FAFB)
val LightOnBackground = Color(0xFF171D1E)
val LightSurface = Color(0xFFF5FAFB)
val LightOnSurface = Color(0xFF171D1E)
val LightSurfaceVariant = Color(0xFFDBE4E6)
val LightOnSurfaceVariant = Color(0xFF3F484A)
val LightOutline = Color(0xFF6F797B)
val LightOutlineVariant = Color(0xFFBFC8CA)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFEFF5F6)
val LightSurfaceContainer = Color(0xFFE9EFF0)
val LightSurfaceContainerHigh = Color(0xFFE3E9EA)
val LightSurfaceContainerHighest = Color(0xFFDEE3E5)
val LightSurfaceDim = Color(0xFFD5DBDC)
val LightSurfaceBright = Color(0xFFF5FAFB)
val LightInverseSurface = Color(0xFF2B3133)
val LightInverseOnSurface = Color(0xFFECF2F3)
val LightInversePrimary = Color(0xFF84D2E6)
val LightScrim = Color(0xFF000000)

// ---------- Dark ----------
val DarkPrimary = Color(0xFF84D2E6)
val DarkOnPrimary = Color(0xFF00363F)
val DarkPrimaryContainer = Color(0xFF004E5C)
val DarkOnPrimaryContainer = Color(0xFFB3EBF7)
val DarkSecondary = Color(0xFFB1CBD1)
val DarkOnSecondary = Color(0xFF1C3439)
val DarkSecondaryContainer = Color(0xFF334A50)
val DarkOnSecondaryContainer = Color(0xFFCDE7ED)
val DarkTertiary = Color(0xFFB1C8E8)
val DarkOnTertiary = Color(0xFF1A3148)
val DarkTertiaryContainer = Color(0xFF31485F)
val DarkOnTertiaryContainer = Color(0xFFD0E4FF)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkBackground = Color(0xFF0F1416)
val DarkOnBackground = Color(0xFFDEE3E5)
val DarkSurface = Color(0xFF0F1416)
val DarkOnSurface = Color(0xFFDEE3E5)
val DarkSurfaceVariant = Color(0xFF3F484A)
val DarkOnSurfaceVariant = Color(0xFFBFC8CA)
val DarkOutline = Color(0xFF899294)
val DarkOutlineVariant = Color(0xFF3F484A)
val DarkSurfaceContainerLowest = Color(0xFF0A0F10)
val DarkSurfaceContainerLow = Color(0xFF171D1E)
val DarkSurfaceContainer = Color(0xFF1B2122)
val DarkSurfaceContainerHigh = Color(0xFF252B2C)
val DarkSurfaceContainerHighest = Color(0xFF303637)
val DarkSurfaceDim = Color(0xFF0F1416)
val DarkSurfaceBright = Color(0xFF353A3C)
val DarkInverseSurface = Color(0xFFDEE3E5)
val DarkInverseOnSurface = Color(0xFF2B3133)
val DarkInversePrimary = Color(0xFF00687A)
val DarkScrim = Color(0xFF000000)

/** Token semantik status file (di luar ColorScheme M3). */
@Immutable
data class StatusColors(
    val safe: Color,
    val onSafe: Color,
    val safeContainer: Color,
    val onSafeContainer: Color,
    val fresh: Color,
    val onFresh: Color,
    val freshContainer: Color,
    val onFreshContainer: Color,
    val unsafe: Color,
    val onUnsafe: Color,
    val unsafeContainer: Color,
    val onUnsafeContainer: Color,
    val pending: Color,
    val onPending: Color,
    val pendingContainer: Color,
    val onPendingContainer: Color,
)

val LightStatusColors = StatusColors(
    safe = Color(0xFF1B6B4A),
    onSafe = Color(0xFFFFFFFF),
    safeContainer = Color(0xFFB5F1CF),
    onSafeContainer = Color(0xFF002113),
    fresh = Color(0xFF745B00),
    onFresh = Color(0xFFFFFFFF),
    freshContainer = Color(0xFFFFE08A),
    onFreshContainer = Color(0xFF241A00),
    unsafe = Color(0xFF8A4F00),
    onUnsafe = Color(0xFFFFFFFF),
    unsafeContainer = Color(0xFFFFDCBF),
    onUnsafeContainer = Color(0xFF2D1600),
    pending = Color(0xFF4A6268),
    onPending = Color(0xFFFFFFFF),
    pendingContainer = Color(0xFFCDE7ED),
    onPendingContainer = Color(0xFF051F24),
)

val DarkStatusColors = StatusColors(
    safe = Color(0xFF8FD8B0),
    onSafe = Color(0xFF003822),
    safeContainer = Color(0xFF005234),
    onSafeContainer = Color(0xFFABF5CB),
    fresh = Color(0xFFE9C34A),
    onFresh = Color(0xFF3D2E00),
    freshContainer = Color(0xFF584400),
    onFreshContainer = Color(0xFFFFE08A),
    unsafe = Color(0xFFFFB874),
    onUnsafe = Color(0xFF4A2800),
    unsafeContainer = Color(0xFF6A3C00),
    onUnsafeContainer = Color(0xFFFFDCBF),
    pending = Color(0xFFB1CBD1),
    onPending = Color(0xFF1C3439),
    pendingContainer = Color(0xFF334A50),
    onPendingContainer = Color(0xFFCDE7ED),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }
