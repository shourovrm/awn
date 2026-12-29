package app.awn.quran.core.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A 1 dp line along the top edge, for a bar that has the colour of the page above it. */
fun Modifier.hairlineTop(color: Color): Modifier = drawBehind {
    drawRect(color, size = Size(size.width, 1.dp.toPx()))
}

/** A 1 dp line along the bottom edge, for a bar that has the colour of the page below it. */
fun Modifier.hairlineBottom(color: Color): Modifier = drawBehind {
    val thickness = 1.dp.toPx()
    drawRect(color, Offset(0f, size.height - thickness), Size(size.width, thickness))
}
