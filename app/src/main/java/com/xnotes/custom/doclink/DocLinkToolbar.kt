package com.xnotes.custom.doclink

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.xnotes.R
import com.xnotes.ui.Editor
import com.xnotes.ui.ToolbarIcon
import com.xnotes.ui.icons.XnotesIcons

/** Le bouton Lien dans la barre d'outils personnalisable. */
object DocLinkToolbar {

    @Composable
    fun Button(editor: Editor) {
        val session = DocLinks.sessionOf(editor)
        ToolbarIcon(
            XnotesIcons.link,
            stringResource(R.string.tool_doc_link),
            active = session.picking,
            enabled = !editor.readOnly && !editor.canvasOpen,
        ) {
            DocLinks.startPick(editor)
        }
        if (session.picking) {
            DocLinkPicker(
                editor,
                onDismiss = { DocLinks.cancelPick(editor) },
                onPick = { entry, page -> DocLinks.place(editor, entry, page) },
            )
        }
    }
}
