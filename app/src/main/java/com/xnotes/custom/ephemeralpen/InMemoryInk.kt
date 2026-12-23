package com.xnotes.custom.ephemeralpen

import com.xnotes.core.model.Stroke
import com.xnotes.core.pal.Renderer

/**
 * Traits gardés en mémoire vive : ni page, ni historique, ni fichier.
 *
 * Le stylo éphémère et l'ardoise de brouillon y déposent la même [Stroke] que le
 * pipeline d'encre vient de construire ; [paint] la dessine comme le canevas le ferait.
 */
class InMemoryInk {

    class Held(val stroke: Stroke, val pageIndex: Int)

    val strokes = mutableListOf<Held>()

    fun add(stroke: Stroke, pageIndex: Int = 0) {
        strokes.add(Held(stroke, pageIndex))
    }

    fun wipe() {
        strokes.clear()
    }

    companion object {
        fun paint(r: Renderer, stroke: Stroke) {
            r.saveLayerBlended(stroke.paintBounds(), 1.0, stroke.blendMode)
            stroke.paint(r)
            r.restore()
        }
    }
}
