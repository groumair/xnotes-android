package com.xnotes.custom.freetable

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.xnotes.R
import com.xnotes.ui.Editor
import com.xnotes.ui.ToolbarIcon
import com.xnotes.ui.icons.XnotesIcons

/** Le bouton Tableau dans la barre d'outils personnalisable. */
object FreeTableToolbar {

    @Composable
    fun Button(editor: Editor) {
        val session = FreeTables.sessionOf(editor)
        ToolbarIcon(
            XnotesIcons.tableEdit,
            stringResource(R.string.tool_free_table),
            active = session.inserting || session.editing,
            enabled = !editor.readOnly && !editor.canvasOpen,
        ) {
            FreeTables.startInsert(editor)
        }
        if (session.inserting) {
            FreeTableDialog(
                onDismiss = { FreeTables.cancelInsert(editor) },
                onInsert = { rows, cols -> FreeTables.insert(editor, rows, cols) },
            )
        }
    }
}
