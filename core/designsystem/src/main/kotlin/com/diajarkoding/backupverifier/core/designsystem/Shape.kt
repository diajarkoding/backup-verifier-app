package com.diajarkoding.backupverifier.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val BvShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),   // TextField, Snackbar
    small = RoundedCornerShape(8.dp),        // FilterChip, thumbnail, status chip (6dp custom)
    medium = RoundedCornerShape(12.dp),      // Card, banner
    large = RoundedCornerShape(16.dp),       // Extended FAB
    extraLarge = RoundedCornerShape(28.dp),  // AlertDialog, ModalBottomSheet (atas)
)

/** Chip status file (Terverifikasi, Masih baru, dll). */
val StatusChipShape = RoundedCornerShape(6.dp)

object Spacing {
    val xxs = 2.dp; val xs = 4.dp; val sm = 8.dp; val md = 12.dp
    val lg = 16.dp; val xl = 24.dp; val xxl = 32.dp
    val screenPadding = 16.dp
    val minTouchTarget = 48.dp
}
