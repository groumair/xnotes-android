package com.xnotes.custom.toolcolors

import com.xnotes.core.model.Rgba
import com.xnotes.format.JsonPull
import com.xnotes.format.JsonWrite

/** Lit et écrit l'objet `tool_colors` du document. Omis quand il est vide, pour laisser les anciennes notes inchangées. */
object ToolColorCodec {

    private const val DARK = "dark"
    private const val LIGHT = "light"

    internal fun write(j: JsonWrite, memory: ToolColorMemory) {
        if (memory.isEmpty) return
        j.name("tool_colors").beginObject()
        j.name("inks").beginObject()
        for ((key, ink) in memory.inks) {
            j.name(key).beginObject()
            j.name("color").value(hexOf(ink.color))
            if (ink.swatch >= 0) j.name("swatch").value(ink.swatch)
            j.name("theme").value(if (ink.dark) DARK else LIGHT)
            j.endObject()
        }
        j.endObject()
        j.name("fonts").beginObject()
        for ((key, color) in memory.fonts) j.name(key).value(hexOf(color))
        j.endObject()
        j.endObject()
    }

    internal fun read(p: JsonPull): ToolColorMemory {
        val inks = LinkedHashMap<String, ToolInk>()
        val fonts = LinkedHashMap<String, Rgba>()
        eachField(p) { name ->
            when (name) {
                "inks" -> eachField(p) { key -> readInk(p)?.let { inks[key] = it } }
                "fonts" -> eachField(p) { key -> Rgba.fromHex(stringOrNull(p))?.let { fonts[key] = it } }
                else -> p.skipValue()
            }
        }
        return ToolColorMemory(inks, fonts)
    }

    private fun readInk(p: JsonPull): ToolInk? {
        var color: Rgba? = null
        var swatch = ToolInk.NO_SWATCH
        var dark = true
        eachField(p) { name ->
            when (name) {
                "color" -> color = Rgba.fromHex(stringOrNull(p))
                "swatch" -> swatch = intOr(p, ToolInk.NO_SWATCH).coerceAtLeast(ToolInk.NO_SWATCH)
                "theme" -> dark = stringOrNull(p) != LIGHT
                else -> p.skipValue()
            }
        }
        return color?.let { ToolInk(it, swatch, dark) }
    }

    /** Parcourt l'objet courant ; [read] doit consommer chaque valeur. Autre chose qu'un objet est ignoré. */
    private fun eachField(p: JsonPull, read: (String) -> Unit) {
        if (p.peek() != JsonPull.Token.BEGIN_OBJECT) return p.skipValue()
        p.beginObject()
        while (p.hasNext()) read(p.nextName())
        p.endObject()
    }

    /** `#aarrggbb`, que [Rgba.fromHex] relit avec son opacité. */
    private fun hexOf(c: Rgba): String = "#" + c.toArgb().toUInt().toString(16).padStart(8, '0')

    private fun stringOrNull(p: JsonPull): String? {
        if (p.peek() == JsonPull.Token.STRING) return p.nextString()
        p.skipValue()
        return null
    }

    private fun intOr(p: JsonPull, def: Int): Int {
        if (p.peek() == JsonPull.Token.NUMBER) return p.nextDouble().toInt()
        p.skipValue()
        return def
    }
}
