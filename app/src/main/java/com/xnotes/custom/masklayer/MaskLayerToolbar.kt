package com.xnotes.custom.masklayer

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.ui.Editor
import com.xnotes.ui.ToolbarIcon
import com.xnotes.ui.icons.XnotesIcons

/** Les boutons du calque masquable dans la barre d'une note. */
object MaskLayerToolbar {

    /** Un crayon posé sur une feuille décalée, pour le calque d'annotation. */
    private val penIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "maskPen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M15 3.5 19.5 8 8.5 19 3 20.5 4.5 15Z M12 19h9 v3 h-9z M14 16h9 v2 h-9z",
            ).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

    @Composable
    fun PenButton(editor: Editor) {
        val armed = MaskLayer.isArmed(editor)
        ToolbarIcon(penIcon, stringResource(R.string.tool_mask_pen), active = armed) {
            if (armed) MaskLayer.disarm(editor) else MaskLayer.arm(editor)
        }
    }

    @Composable
    fun VisibilityButton(editor: Editor) {
        val hidden = MaskLayer.isHidden(editor)
        val label = stringResource(if (hidden) R.string.mask_layer_show else R.string.mask_layer_hide)
        ToolbarIcon(
            if (hidden) XnotesIcons.eyeOff else XnotesIcons.eye,
            label,
            active = hidden,
        ) {
            MaskLayer.toggleVisibility(editor)
        }
    }
}
