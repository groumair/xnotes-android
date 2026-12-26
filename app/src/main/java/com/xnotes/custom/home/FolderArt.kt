package com.xnotes.custom.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.xnotes.core.model.Rgba
import com.xnotes.ui.codeTint
import com.xnotes.ui.theme.LocalPalette

/** Couleur d'écriture sur le volet : sombre sur un fond clair, blanche sinon. */
internal fun folderInk(color: Color): Color {
    val y = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
    return if (y > 0.55f) Color(0xFF222222) else Color.White
}

@Composable
internal fun folderFill(color: Rgba?): Color {
    val palette = LocalPalette.current
    return color?.let { codeTint(it, palette) }
        ?: if (palette.isDark) Color(0xFF5C5C5E) else Color(0xFFE8E8ED)
}

/**
 * Dossier style Samsung Notes : onglet à gauche, feuilles blanches en haut à droite,
 * volet avant arrondi. [papers] n'affiche les feuilles que s'il y a du contenu.
 */
@Composable
fun FolderGlyph(color: Color, papers: Boolean, modifier: Modifier = Modifier) {
    val tab = Color(
        red = (color.red * 0.88f).coerceIn(0f, 1f),
        green = (color.green * 0.88f).coerceIn(0f, 1f),
        blue = (color.blue * 0.88f).coerceIn(0f, 1f),
        alpha = color.alpha,
    )
    Canvas(
        modifier.graphicsLayer {
            shadowElevation = 5.dp.toPx()
            shape = RoundedCornerShape(16.dp)
            clip = false
        },
    ) {
        val w = size.width
        val h = size.height
        val bodyTop = h * 0.14f
        val r = w * 0.16f
        val bodyR = CornerRadius(r, r)
        if (papers) {
            val pw = w * 0.56f
            val ph = h * 0.34f
            val px = w * 0.38f
            val pr = CornerRadius(r * 0.42f, r * 0.42f)
            drawRoundRect(Color.White, Offset(px + 7.dp.toPx(), 0f), Size(pw, ph), pr)
            drawRoundRect(Color(0xFFF4F4F6), Offset(px, 5.dp.toPx()), Size(pw, ph), pr)
        }
        val tabW = w * 0.44f
        val tabH = bodyTop + r
        drawRoundRect(tab, Offset.Zero, Size(tabW, tabH), CornerRadius(r * 0.72f, r * 0.72f))
        drawRoundRect(color, Offset(0f, bodyTop), Size(w, h - bodyTop), bodyR)
        drawRoundRect(
            Color.White.copy(alpha = if (color.luminance() > 0.55f) 0.28f else 0.16f),
            Offset(0f, bodyTop),
            Size(w, (h - bodyTop) * 0.42f),
            bodyR,
        )
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
