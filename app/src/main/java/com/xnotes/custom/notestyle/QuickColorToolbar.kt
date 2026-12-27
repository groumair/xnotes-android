package com.xnotes.custom.notestyle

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

/** Pose sur la note ouverte la barre de couleurs rapides définie dans les paramètres. */
object QuickColorToolbar {

    private val icon: ImageVector by lazy {
        ImageVector.Builder(
            name = "quickColors",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M4 8h16 M4 12h16 M4 16h10",
            ).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

    fun resolved(style: NoteStyle, global: QuickColors): QuickColors = style.quickColors ?: global

    fun applyToCurrentNote(editor: Editor) {
        if (editor.canvasOpen || editor.readOnly) return
        editor.showQuickColors(resolved(editor.preferences.noteStyle, QuickColorBinding.globalColors(editor)))
        QuickColorBinding.onColorPicked(editor)
    }

    @Composable
    fun Button(editor: Editor) {
        ToolbarIcon(
            icon,
            stringResource(R.string.tool_quick_colors),
            enabled = !editor.readOnly && !editor.canvasOpen,
        ) {
            applyToCurrentNote(editor)
        }
    }
}
