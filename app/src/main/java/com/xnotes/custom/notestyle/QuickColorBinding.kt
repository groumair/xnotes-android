package com.xnotes.custom.notestyle

import com.xnotes.core.model.Document
import com.xnotes.settings.Settings
import com.xnotes.ui.Editor
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * Les pastilles affichées suivent le document ouvert, ou la palette générale s'il n'en a pas.
 * La palette générale reste dans les réglages : [keepGlobal] l'y remet avant chaque sauvegarde.
 */
object QuickColorBinding {

    private class Session {
        var global: QuickColors? = null
        var showingDocument = false
        var document = WeakReference<Document>(null)
        var tick = 0
    }

    private val sessions = WeakHashMap<Editor, Session>()

    private const val SAVE_DELAY_MS = 600L

    fun onSettingsLoaded(editor: Editor) {
        val session = sessions.getOrPut(editor) { Session() }
        session.global = editor.quickColors()
        session.showingDocument = false
        applyShown(editor, session)
    }

    fun onCanvasShown(editor: Editor) {
        val session = sessions.getOrPut(editor) { Session() }
        showGlobal(editor, session)
    }

    fun onDocumentShown(editor: Editor) {
        val session = sessions.getOrPut(editor) { Session() }
        applyShown(editor, session)
    }

    /** Une pastille a été choisie ou recolorée. Une recoloration donne à la note sa propre copie. */
    fun onColorPicked(editor: Editor) {
        val session = sessions.getOrPut(editor) { Session() }
        val current = editor.quickColors()
        if (editor.canvasOpen) {
            session.global = current
            session.showingDocument = false
            return
        }
        val document = editor.state.document
        val stored = document.quickColors
        if (stored == current) return
        if (stored == null && current == session.global) return
        document.quickColors = current
        session.showingDocument = true
        session.document = WeakReference(document)
        markDirty(editor, session, document)
    }

    /** La palette générale, même si la barre montre actuellement celle du document. */
    fun globalColors(editor: Editor): QuickColors =
        sessions[editor]?.global ?: editor.quickColors()

    /**
     * Si la barre montre les pastilles d'une note, [settings] reprend la palette générale
     * plutôt que celles du document ouvert.
     */
    fun keepGlobal(editor: Editor, settings: Settings): Settings {
        val session = sessions[editor] ?: return settings
        if (!session.showingDocument) {
            session.global = editor.quickColors()
            return settings
        }
        val global = session.global ?: return settings
        return settings.copy(toolbarColorsDark = global.dark, toolbarColorsLight = global.light)
    }

    private fun applyShown(editor: Editor, session: Session) {
        if (editor.canvasOpen) {
            showGlobal(editor, session)
            return
        }
        val colors = editor.state.document.quickColors
        if (colors == null) {
            showGlobal(editor, session)
            return
        }
        editor.showQuickColors(colors)
        session.showingDocument = true
        session.document = WeakReference(editor.state.document)
    }

    private fun showGlobal(editor: Editor, session: Session) {
        val global = session.global ?: editor.quickColors().also { session.global = it }
        editor.showQuickColors(global)
        session.showingDocument = false
    }

    private fun markDirty(editor: Editor, session: Session, document: Document) {
        if (editor.autosaveUri == null || editor.openIsPdf || editor.readOnly) return
        document.dirty = true
        val tick = ++session.tick
        editor.view.postDelayed({
            if (session.tick == tick && editor.state.document === document && document.dirty) editor.refreshContent()
        }, SAVE_DELAY_MS)
    }
}
