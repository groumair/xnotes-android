package com.xnotes.custom.notestyle

import com.xnotes.core.model.Document

/** Pose le style par défaut sur une note neuve. Un PDF importé garde ses propres marges et pastilles. */
object NoteStyles {
    fun stamp(doc: Document, style: NoteStyle) {
        if (doc.hasPdf) return
        doc.margins = style.margins
        doc.footer = style.footer
        doc.quickColors = style.quickColors
    }
}
