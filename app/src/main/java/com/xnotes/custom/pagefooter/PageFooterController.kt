package com.xnotes.custom.pagefooter

import androidx.compose.runtime.snapshotFlow
import com.xnotes.ui.Editor
import java.util.WeakHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Applies a footer setting to the open note, and redraws when the title (hence a TITLE zone) changes. */
object PageFooterController {

    private class Session {
        var lastTitle: String? = null
        var job: Job? = null
    }

    private val sessions = WeakHashMap<Editor, Session>()
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    fun attach(editor: Editor) {
        val session = sessions.getOrPut(editor) { Session() }
        if (session.job != null) return
        session.lastTitle = editor.title
        session.job = scope.launch {
            snapshotFlow { editor.title }.collect { title ->
                if (session.lastTitle == title) return@collect
                session.lastTitle = title
                redrawIfTitled(editor)
            }
        }
    }

    fun apply(editor: Editor, footer: PageFooter) {
        val doc = editor.state.document
        if (doc.footer == footer) return
        doc.footer = footer
        doc.dirty = true
        editor.state.invalidateAllBackgrounds()
        editor.refreshContent()
        editor.view.requestRender()
    }

    private fun redrawIfTitled(editor: Editor) {
        val footer = editor.state.document.footer
        if (!footer.enabled) return
        if (footer.left.content != FooterContent.TITLE && footer.right.content != FooterContent.TITLE) return
        editor.state.invalidateAllBackgrounds()
        editor.refreshContent()
        editor.view.requestRender()
    }
}
