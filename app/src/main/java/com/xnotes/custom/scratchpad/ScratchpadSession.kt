package com.xnotes.custom.scratchpad

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.Stroke
import com.xnotes.core.tools.Tool
import com.xnotes.core.tools.ToolConfig
import com.xnotes.custom.ephemeralpen.InMemoryInk
import com.xnotes.ui.Editor
import com.xnotes.ui.InfiniteEditor
import com.xnotes.ui.ToolPopupHost
import java.util.WeakHashMap
import kotlin.math.abs

/**
 * État d'une ardoise de brouillon : ouverte ou fermée, et les traits qu'elle tient en RAM.
 *
 * [close] est le seul point d'effacement. Chaque hôte ([Editor] ou [InfiniteEditor]) a sa
 * propre session. Position et taille de la fenêtre survivent à [close] ; le contenu, non.
 */
class ScratchpadSession {

    var isOpen by mutableStateOf(false)
        private set

    val ink = InMemoryInk()

    var live: Stroke? = null

    /** Le document sur lequel le panneau a été ouvert ; comparé par identité. */
    var document: Any? = null
        private set

    var style: Style? = null
        private set

    /** Incrémenté à chaque vidage, pour que la vue jette son bitmap. */
    var epoch = 0
        private set

    /** Coin supérieur gauche, en dp. NaN tant que la fenêtre n'a pas été placée. */
    var winX by mutableFloatStateOf(Float.NaN)
    var winY by mutableFloatStateOf(Float.NaN)
    var winW by mutableFloatStateOf(DEFAULT_W)
    var winH by mutableFloatStateOf(DEFAULT_H)

    fun open(document: Any, style: Style) {
        ink.wipe()
        live = null
        this.document = document
        this.style = style
        epoch++
        isOpen = true
    }

    fun close() {
        isOpen = false
        live = null
        ink.wipe()
        document = null
        style = null
        epoch++
    }

    fun toggle(document: Any, style: Style) {
        if (isOpen) close() else open(document, style)
    }

    /** Recadre la fenêtre dans [availW] × [availH] dp, et la place à droite au premier passage. */
    fun fit(availW: Float, availH: Float) {
        if (availW <= 0f || availH <= 0f) return
        val minW = minOf(MIN_W, availW)
        val minH = minOf(MIN_H, availH)
        winW = winW.coerceIn(minW, availW)
        winH = winH.coerceIn(minH, availH)
        if (winX.isNaN() || winY.isNaN()) {
            winX = (availW - winW).coerceAtLeast(0f)
            winY = ((availH - winH) / 2f).coerceAtLeast(0f)
        } else {
            winX = winX.coerceIn(0f, (availW - winW).coerceAtLeast(0f))
            winY = winY.coerceIn(0f, (availH - winH).coerceAtLeast(0f))
        }
    }

    fun moveBy(dxDp: Float, dyDp: Float, availW: Float, availH: Float) {
        if (winX.isNaN() || winY.isNaN()) fit(availW, availH)
        winX += dxDp
        winY += dyDp
        fit(availW, availH)
    }

    /** Agrandit depuis le coin supérieur gauche, sans le déplacer. */
    fun resizeBy(dxDp: Float, dyDp: Float, availW: Float, availH: Float) {
        if (winX.isNaN() || winY.isNaN()) fit(availW, availH)
        val minW = minOf(MIN_W, availW)
        val minH = minOf(MIN_H, availH)
        val maxW = (availW - winX).coerceAtLeast(minW).coerceAtMost(availW)
        val maxH = (availH - winY).coerceAtLeast(minH).coerceAtMost(availH)
        winW = (winW + dxDp).coerceIn(minW, maxW)
        winH = (winH + dyDp).coerceIn(minH, maxH)
    }

    class Style(
        val config: ToolConfig,
        val paper: Rgba,
        val speedScale: Double,
    )

    companion object {
        const val DEFAULT_W = 360f
        const val DEFAULT_H = 300f
        const val MIN_W = 240f
        const val MIN_H = 200f

        private val sessions = WeakHashMap<ToolPopupHost, ScratchpadSession>()

        fun of(host: ToolPopupHost): ScratchpadSession = sessions.getOrPut(host) { ScratchpadSession() }

        fun hostOf(editor: Editor): ToolPopupHost =
            if (editor.canvasOpen) editor.infinite else editor

        fun documentOf(host: ToolPopupHost): Any = when (host) {
            is Editor -> host.state.document
            is InfiniteEditor -> host.document
            else -> host
        }

        fun styleOf(host: ToolPopupHost, density: Double, text: Rgba): Style {
            val cfg0 = host.toolConfig(Tool.PEN)
            val ink = cfg0.colorOverride ?: inkOf(host)
            val paper = host.hostPaperColor
            val zoom = host.hostZoom
            val color = if (abs(ink.luminance() - paper.luminance()) < 0.18) text else ink
            val width = if (cfg0.scale) cfg0.baseWidth * zoom else cfg0.baseWidth
            val cfg = cfg0.copy(rgba = color, baseWidth = width.coerceAtLeast(0.5), scale = true)
            return Style(cfg, paper, 1.0 / density.coerceAtLeast(1e-9))
        }

        private fun inkOf(host: ToolPopupHost): Rgba = when (host) {
            is Editor -> host.controller.inkColor
            is InfiniteEditor -> host.inkColor
            else -> host.toolConfig(Tool.PEN).rgba
        }
    }
}
