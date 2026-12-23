package com.xnotes.custom.scratchpad

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.ui.ToolPopupHost
import com.xnotes.ui.ToolbarIcon
import com.xnotes.ui.theme.LocalPalette

/** Le bouton du brouillon dans la barre d'outils personnalisable. */
object ScratchpadToolbar {

    /** Une ardoise avec un trait. */
    private val icon: ImageVector by lazy {
        ImageVector.Builder(
            name = "scratchpad",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M6 3h9a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M8 8h7 M8 12h7 M8 16h4",
            ).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

    @Composable
    fun Button(host: ToolPopupHost) {
        val session = remember(host) { ScratchpadSession.of(host) }
        val density = LocalDensity.current.density.toDouble()
        val text = LocalPalette.current.text
        ToolbarIcon(icon, stringResource(R.string.tool_scratchpad), active = session.isOpen) {
            session.toggle(
                ScratchpadSession.documentOf(host),
                ScratchpadSession.styleOf(host, density, text),
            )
        }
    }
}
