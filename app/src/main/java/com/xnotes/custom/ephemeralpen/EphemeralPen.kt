package com.xnotes.custom.ephemeralpen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.canvas.InteractionController
import com.xnotes.core.model.Document
import com.xnotes.core.model.Stroke
import com.xnotes.core.pal.Renderer
import com.xnotes.core.tools.Tool
import com.xnotes.ui.Editor
import java.util.WeakHashMap

/**
 * Stylo éphémère : un brouillon tracé sur la page, gardé en mémoire vive uniquement.
 *
 * Il réutilise le pipeline d'encre de [Tool.PEN], mais ses traits n'entrent ni dans la page, ni
 * dans l'historique, ni dans le cache d'encre. Ils disparaissent dès qu'on quitte l'outil.
 */
object EphemeralPen {

    private class Held(val stroke: Stroke, val pageIndex: Int)

    private class Session {
        var armed by mutableStateOf(false)

        /** Vrai pendant que [arm] sélectionne le stylo, pour ne pas se désarmer soi-même. */
        var arming = false
        val strokes = mutableListOf<Held>()

        /** Le document sur lequel [strokes] a été tracé. */
        var document: Document? = null

        fun wipe() {
            strokes.clear()
            document = null
        }
    }

    /** Une session par volet. La session ne doit jamais référencer sa clé. */
    private val sessions = WeakHashMap<InteractionController, Session>()

    fun attach(editor: Editor) {
        sessions.getOrPut(editor.controller) { Session() }
    }

    fun isArmed(controller: InteractionController): Boolean = sessions[controller]?.armed == true

    fun isArmed(editor: Editor): Boolean = isArmed(editor.controller)

    /** Le stylo natif est armé en dessous : son bouton ne doit pas paraître actif. */
    fun suppressesNativeHighlight(editor: Editor): Boolean = isArmed(editor)

    fun arm(editor: Editor) {
        val session = sessions[editor.controller] ?: return
        session.arming = true
        editor.selectTool(Tool.PEN)
        session.arming = false
        session.armed = true
        editor.view.requestRender()
    }

    fun disarm(editor: Editor) {
        sessions[editor.controller]?.armed = false
        clear(editor)
    }

    fun clear(editor: Editor) {
        sessions[editor.controller]?.wipe()
        editor.view.requestRender()
    }

    fun onNativeToolSelected(editor: Editor) {
        val session = sessions[editor.controller] ?: return
        if (session.armed && !session.arming) disarm(editor)
    }

    /** Garde [stroke] en mémoire si le mode est armé ; l'appelant ne doit alors rien enregistrer. */
    fun tryHold(controller: InteractionController, stroke: Stroke, pageIndex: Int): Boolean {
        val session = sessions[controller] ?: return false
        if (!session.armed) return false
        if (session.document !== controller.document) {
            session.wipe()
            session.document = controller.document
        }
        session.strokes.add(Held(stroke, pageIndex))
        controller.frontInk?.holdFading(stroke)
        return true
    }

    fun drawOverlay(editor: Editor, r: Renderer) {
        val controller = editor.controller
        val session = sessions[controller] ?: return
        // Certaines actions changent d'outil sans passer par Editor.selectTool (le crayon d'une zone
        // de texte, par exemple). SELECT est toléré : un appui long ne fait que l'emprunter.
        if (session.armed && controller.tool != Tool.PEN && controller.tool != Tool.SELECT) disarm(editor)
        // Une nouvelle note remplace le document sans passer par replaceDocument.
        val state = editor.state
        if (session.document !== state.document) session.wipe()
        if (session.strokes.isEmpty()) return

        val origin = state.origin()
        r.withSave {
            r.translate(origin.x, origin.y)
            r.scale(state.zoom, state.zoom)
            for (held in session.strokes) {
                // Encore sur le tampon avant, qui le dessinerait sinon une seconde fois.
                if (controller.frontInk?.holding(held.stroke) == true) continue
                val rect = state.pageRects.getOrNull(held.pageIndex) ?: continue
                val page = state.document.pages.getOrNull(held.pageIndex) ?: continue
                r.withSave {
                    r.clipRect(rect)
                    r.translate(rect.left, rect.top)
                    state.applyPageTransform(r, page)
                    r.saveLayerBlended(held.stroke.paintBounds(), 1.0, held.stroke.blendMode)
                    held.stroke.paint(r)
                    r.restore()
                }
            }
        }
    }
}
