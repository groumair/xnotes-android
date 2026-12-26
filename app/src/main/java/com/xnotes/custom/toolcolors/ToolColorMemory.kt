package com.xnotes.custom.toolcolors

import com.xnotes.core.model.Rgba
import com.xnotes.core.tools.Tool

/** La dernière encre d'un outil : sa couleur exacte, et la pastille du thème où elle a été prise. */
data class ToolInk(
    val color: Rgba,
    /** Rang de la pastille dans la barre, ou [NO_SWATCH] pour une couleur absente des pastilles. */
    val swatch: Int = NO_SWATCH,
    /** Vrai si la pastille est celle du thème sombre. */
    val dark: Boolean = true,
) {
    companion object {
        const val NO_SWATCH = -1
    }
}

/**
 * Les dernières couleurs utilisées dans un document, par outil. Immuable et remplacée en bloc :
 * les copies du document destinées à la sauvegarde la partagent sans risque.
 */
data class ToolColorMemory(
    val inks: Map<String, ToolInk> = emptyMap(),
    /** Couleurs de police, pour [Tool.TEXT] et [Tool.TEXT_BOX] ; absente quand elle est automatique. */
    val fonts: Map<String, Rgba> = emptyMap(),
) {
    val isEmpty: Boolean get() = inks.isEmpty() && fonts.isEmpty()

    fun withInk(key: String, ink: ToolInk): ToolColorMemory =
        if (inks[key] == ink) this else copy(inks = inks + (key to ink))

    fun withFont(key: String, color: Rgba?): ToolColorMemory = when {
        fonts[key] == color -> this
        color == null -> copy(fonts = fonts - key)
        else -> copy(fonts = fonts + (key to color))
    }

    companion object {
        val EMPTY = ToolColorMemory()

        /** Le stylo éphémère et le stylo calque reposent sur [Tool.PEN] : il leur faut leur propre clé. */
        const val EPHEMERAL_PEN = "ephemeral_pen"
        const val MASK_PEN = "mask_pen"

        /** La clé de [tool], ou null pour un outil sans couleur. */
        fun keyOf(tool: Tool, ephemeral: Boolean = false, mask: Boolean = false): String? = when {
            tool == Tool.PEN && ephemeral -> EPHEMERAL_PEN
            tool == Tool.PEN && mask -> MASK_PEN
            tool.isStroke -> tool.id
            tool == Tool.SHAPE || tool == Tool.TAPE || tool == Tool.MARKUP -> tool.id
            tool == Tool.TEXT || tool == Tool.TEXT_BOX -> tool.id
            else -> null
        }

        /**
         * Ce que [ink] redonne avec les pastilles [swatches] du thème courant, dont les [visible]
         * premières sont affichées. Prise sous l'autre thème, une pastille rend son équivalente.
         */
        fun resolve(ink: ToolInk, swatches: List<Rgba>, visible: Int, dark: Boolean): ToolInk {
            val partner = if (ink.dark != dark) swatches.getOrNull(ink.swatch) else null
            val color = partner ?: ink.color
            val shown = swatches.take(visible)
            val index = if (shown.getOrNull(ink.swatch) == color) ink.swatch else shown.indexOf(color)
            return ToolInk(color, index, dark)
        }
    }
}
