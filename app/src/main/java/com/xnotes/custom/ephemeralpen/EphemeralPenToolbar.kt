package com.xnotes.custom.ephemeralpen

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

/** Le bouton du stylo éphémère dans la barre d'une note. */
object EphemeralPenToolbar {

    /** Un crayon suivi d'une trace en pointillés. */
    private val icon: ImageVector by lazy {
        ImageVector.Builder(
            name = "ephemeralPen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M15 3.5 19.5 8 8.5 19 3 20.5 4.5 15Z M12.5 6 17 10.5 M13 20.5h2 M18.5 20.5h2",
            ).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

    @Composable
    fun Button(editor: Editor) {
        val armed = EphemeralPen.isArmed(editor)
        ToolbarIcon(icon, stringResource(R.string.tool_ephemeral_pen), active = armed) {
            if (armed) EphemeralPen.disarm(editor) else EphemeralPen.arm(editor)
        }
    }
}
