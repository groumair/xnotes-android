package com.xnotes.custom.masklayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.canvas.InteractionController
import com.xnotes.core.geometry.Rect
import com.xnotes.core.model.CanvasItem
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.Stroke
import com.xnotes.core.tools.Tool
import com.xnotes.core.tools.ToolConfig
import com.xnotes.custom.toolcolors.ToolColors
import com.xnotes.ui.Editor
import java.util.WeakHashMap

/**
 * Stylo / calque masquable : des annotations enregistrées avec la note, que l'on affiche
 * ou masque à la demande. Les traits restent des [Stroke] ordinaires, marqués par
 * [ToolConfig.mask].
 */
object MaskLayer {

    private class Session {
        var armed by mutableStateOf(false)
        var arming = false
        var resuming = false
        var hidden by mutableStateOf(false)
        var document: Document? = null
    }

    private val sessions = WeakHashMap<InteractionController, Session>()

    private fun sessionOf(controller: InteractionController): Session =
        sessions.getOrPut(controller) { Session() }

    private fun sessionOf(editor: Editor): Session {
        val session = sessionOf(editor.controller)
        bind(session, editor.state.document)
        return session
    }

    private fun bind(session: Session, document: Document) {
        if (session.document === document) return
        session.document = document
        session.armed = false
        session.hidden = derivedHidden(document)
    }

    private fun derivedHidden(document: Document): Boolean {
        var any = false
        for (page in document.pages) {
            for (item in page.items) {
                val stroke = item as? Stroke ?: continue
                if (stroke.config.mask == MaskState.NONE) continue
                any = true
                if (stroke.config.mask == MaskState.SHOWN) return false
            }
        }
        return any
    }

    fun isArmed(controller: InteractionController): Boolean = sessions[controller]?.armed == true

    fun isArmed(editor: Editor): Boolean = sessionOf(editor).armed

    fun arm(editor: Editor) {
        val session = sessionOf(editor)
        if (session.hidden) toggleVisibility(editor)
        if (editor.wandEnabled) editor.toggleWand()
        ToolColors.switching(editor) {
            com.xnotes.custom.ephemeralpen.EphemeralPen.disarm(editor)
            session.arming = true
            editor.selectTool(Tool.PEN)
            session.arming = false
            session.armed = true
        }
        editor.view.requestRender()
    }

    fun disarm(editor: Editor) {
        sessions[editor.controller]?.armed = false
        ToolColors.onPenModeChanged(editor)
        editor.view.requestRender()
    }

    fun onToolSelected(editor: Editor, tool: Tool) {
        val session = sessionOf(editor)
        if (!session.armed || session.arming) return
        if (session.resuming && tool == Tool.PEN) return
        if (tool == Tool.ERASER) return
        session.armed = false
        ToolColors.onPenModeChanged(editor)
    }

    fun resuming(editor: Editor, block: () -> Unit) {
        val session = sessionOf(editor)
        session.resuming = true
        try {
            block()
        } finally {
            session.resuming = false
        }
    }

    fun styled(controller: InteractionController, tool: Tool, config: ToolConfig): ToolConfig {
        if (!isArmed(controller) || tool != Tool.PEN) return config
        return config.copy(mask = MaskState.SHOWN)
    }

    fun isHidden(editor: Editor): Boolean = sessionOf(editor).hidden

    fun isHidden(item: CanvasItem): Boolean = item is Stroke && item.config.mask.hidden

    fun hasMaskable(editor: Editor): Boolean {
        sessionOf(editor)
        return editor.state.document.pages.any { page ->
            page.items.any { it is Stroke && it.config.mask != MaskState.NONE }
        }
    }

    fun toggleVisibility(editor: Editor) {
        val session = sessionOf(editor)
        val hide = !session.hidden
        if (hide) {
            editor.controller.clearSelection()
            if (session.armed) disarm(editor)
        }
        session.hidden = hide
        val target = if (hide) MaskState.HIDDEN else MaskState.SHOWN
        val regions = applyMask(editor.state.document, target)
        if (regions.isNotEmpty()) {
            editor.state.refreshInkRegions(regions)
            editor.state.document.dirty = true
            editor.refreshContent()
        }
        editor.view.requestRender()
    }

    fun syncAfterHistory(editor: Editor) {
        val session = sessionOf(editor)
        val target = if (session.hidden) MaskState.HIDDEN else MaskState.SHOWN
        val regions = applyMask(editor.state.document, target)
        if (regions.isNotEmpty()) editor.state.refreshInkRegions(regions)
    }

    private fun applyMask(document: Document, target: MaskState): Map<Page, Rect> {
        val regions = LinkedHashMap<Page, Rect>()
        for (page in document.pages) {
            for (item in page.items) {
                val stroke = item as? Stroke ?: continue
                if (stroke.config.mask == MaskState.NONE) continue
                if (stroke.config.mask == target) continue
                stroke.config = stroke.config.copy(mask = target)
                val b = stroke.paintBounds()
                regions[page] = regions[page]?.union(b) ?: b
            }
        }
        return regions
    }
}
