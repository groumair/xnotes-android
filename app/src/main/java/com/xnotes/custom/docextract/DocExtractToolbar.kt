package com.xnotes.custom.docextract

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.xnotes.R
import com.xnotes.custom.doclink.DocumentPicker
import com.xnotes.ui.Editor
import com.xnotes.ui.ToolbarIcon
import com.xnotes.ui.icons.XnotesIcons

/** Le bouton Extrait dans la barre d'outils personnalisable. */
object DocExtractToolbar {

    @Composable
    fun Button(editor: Editor) {
        val session = DocExtract.sessionOf(editor)
        ToolbarIcon(
            XnotesIcons.crop,
            stringResource(R.string.tool_doc_extract),
            active = session.picking || session.preview != null,
            enabled = !editor.readOnly && !editor.canvasOpen,
        ) {
            DocExtract.startPick(editor)
        }
        if (session.picking) {
            DocumentPicker(
                editor,
                onDismiss = { DocExtract.cancelPick(editor) },
                onPick = { DocExtract.onPicked(editor, it) },
            )
        }
        val preview = session.preview
        if (preview != null) {
            ExtractScreen(
                preview = preview,
                busy = session.capturing,
                onBand = { preview.band = it },
                onBack = { DocExtract.backToPicker(editor) },
                onDismiss = { DocExtract.cancelPick(editor) },
                onConfirm = { DocExtract.confirm(editor) },
            )
        }
    }
}
