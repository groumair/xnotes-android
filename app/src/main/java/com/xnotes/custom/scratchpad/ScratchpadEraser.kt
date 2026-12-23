package com.xnotes.custom.scratchpad

import android.view.MotionEvent
import com.xnotes.canvas.StylusButtonLatch
import com.xnotes.core.geometry.Pt
import com.xnotes.core.model.Rgba
import com.xnotes.core.pal.Pen
import com.xnotes.core.pal.Renderer
import com.xnotes.core.tools.EraseMode
import com.xnotes.core.tools.Tool
import com.xnotes.core.tools.ToolConfig
import com.xnotes.custom.ephemeralpen.InMemoryInk

/**
 * Gomme de l'ardoise : mêmes détection, taille et modes que sur la page, appliqués
 * uniquement à [InMemoryInk].
 */
class ScratchpadEraser {

    var input: Input? = null
    var session: ScratchpadSession? = null
    var onInkChanged: (() -> Unit)? = null

    private val buttons = StylusButtonLatch()
    private var hoverErasing = false

    var cursor: Pt? = null
        private set

    fun radius(): Double {
        val input = input ?: return 0.0
        val cfg = input.eraserConfig()
        val zoom = input.zoom()
        return if (cfg.scale) cfg.baseWidth * zoom else cfg.baseWidth
    }

    fun paintCursor(r: Renderer) {
        val at = cursor ?: return
        val rad = radius()
        if (rad <= 0.0) return
        val color = input?.cursorColor() ?: return
        r.strokeEllipse(at, rad, rad, Pen(color, 1.3, cosmetic = true))
    }

    fun onGenericMotion(e: MotionEvent) {
        if (buttons.onGenericMotion(e) && hoverErasing) stopHoverErase()
    }

    fun onHover(e: MotionEvent) {
        val input = input ?: return
        if (e.actionMasked == MotionEvent.ACTION_HOVER_EXIT) {
            stopHoverErase()
            cursor = null
            return
        }
        val vx = e.x.toDouble()
        val vy = e.y.toDouble()
        val eraserNib = e.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER
        val button = buttons.buttonFor(e)
        val wantErase = input.hover() &&
            toolFor(button) == Tool.ERASER &&
            !StylusButtonLatch.clicks.mayStillClick(e.eventTime)
        when {
            wantErase && hoverErasing -> eraseAt(vx, vy)
            wantErase -> {
                hoverErasing = true
                eraseAt(vx, vy)
            }
            hoverErasing -> stopHoverErase()
            eraserNib -> cursor = Pt(vx, vy)
            else -> cursor = null
        }
    }

    /** Si le bouton a été relâché hors de notre flux, arrête un effacement au survol. */
    fun tick() {
        if (!hoverErasing) return
        val input = input ?: return
        if (toolFor(buttons.pressed) == Tool.ERASER && input.hover()) return
        stopHoverErase()
    }

    fun beginContact(x: Double, y: Double) {
        hoverErasing = false
        eraseAt(x, y)
    }

    fun moveContact(x: Double, y: Double) {
        eraseAt(x, y)
    }

    fun endContact() {
        cursor = null
    }

    fun cancel() {
        hoverErasing = false
        cursor = null
    }

    private fun stopHoverErase() {
        hoverErasing = false
        cursor = null
    }

    private fun toolFor(button: Int): Tool? {
        val input = input ?: return null
        return when (button) {
            StylusButtonLatch.BUTTON_1 -> input.penButtonTool()
            StylusButtonLatch.BUTTON_2 -> input.penButton2Tool()
            else -> null
        }
    }

    /**
     * Outil effectif au moment où la pointe se pose : gomme (embout ou bouton),
     * stylo, ou rien.
     */
    fun actionFor(e: MotionEvent, index: Int, fingerDraws: Boolean): Action {
        val type = e.getToolType(index)
        if (type == MotionEvent.TOOL_TYPE_ERASER) return Action.ERASE
        if (type == MotionEvent.TOOL_TYPE_FINGER || type == MotionEvent.TOOL_TYPE_MOUSE) {
            return if (fingerDraws) Action.DRAW else Action.IGNORE
        }
        if (type != MotionEvent.TOOL_TYPE_STYLUS) return Action.IGNORE
        val button = buttons.buttonFor(e)
        if (button == 0) return Action.DRAW
        val tool = toolFor(button)
        return when {
            tool == null || tool.isStroke -> Action.DRAW
            tool == Tool.ERASER -> Action.ERASE
            else -> Action.IGNORE
        }
    }

    private fun eraseAt(x: Double, y: Double) {
        val session = session ?: return
        session.live = null
        cursor = Pt(x, y)
        val radius = radius()
        if (radius <= 0.0) return
        val area = input?.eraserConfig()?.eraseMode == EraseMode.AREA
        val ink = session.ink
        var changed = false
        if (area) {
            val next = ArrayList<InMemoryInk.Held>(ink.strokes.size)
            for (held in ink.strokes) {
                val frags = held.stroke.erasedBy(x, y, radius)
                if (frags == null) {
                    next.add(held)
                } else {
                    changed = true
                    for (f in frags) next.add(InMemoryInk.Held(f, held.pageIndex))
                }
            }
            if (changed) {
                ink.strokes.clear()
                ink.strokes.addAll(next)
            }
        } else {
            changed = ink.strokes.removeAll { it.stroke.intersectsCircle(x, y, radius) }
        }
        if (changed) onInkChanged?.invoke()
    }

    enum class Action { DRAW, ERASE, IGNORE }

    class Input(
        val penButtonTool: () -> Tool?,
        val penButton2Tool: () -> Tool?,
        val hover: () -> Boolean,
        val eraserConfig: () -> ToolConfig,
        val zoom: () -> Double,
        val cursorColor: () -> Rgba,
    )
}
