package dev.playground.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Cantos do guia: sm 4, DEFAULT 8, md 12 (campos e botões), lg 16 (cards), xl 24.
 * Pílulas (status) usam [AcademicTheme.pill].
 */
internal val AcademicShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

internal val PillShape = RoundedCornerShape(percent = 50)
