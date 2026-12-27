package com.xnotes.custom.notestyle

import com.xnotes.core.model.Rgba
import com.xnotes.format.JsonPull
import com.xnotes.format.JsonWrite

/** Lit et écrit l'objet `quick_colors` du document. Omis quand il est absent, pour laisser les anciennes notes inchangées. */
object QuickColorsCodec {

    internal fun write(j: JsonWrite, colors: QuickColors?) {
        if (colors == null) return
        j.name("quick_colors").beginObject()
        writeList(j, "dark", colors.dark)
        writeList(j, "light", colors.light)
        j.endObject()
    }

    internal fun read(p: JsonPull): QuickColors? {
        if (p.peek() != JsonPull.Token.BEGIN_OBJECT) {
            p.skipValue()
            return null
        }
        var dark = emptyList<Rgba>()
        var light = emptyList<Rgba>()
        p.beginObject()
        while (p.hasNext()) {
            when (p.nextName()) {
                "dark" -> dark = readList(p)
                "light" -> light = readList(p)
                else -> p.skipValue()
            }
        }
        p.endObject()
        if (dark.isEmpty() && light.isEmpty()) return null
        return QuickColors.filled(dark, light)
    }

    private fun writeList(j: JsonWrite, name: String, colors: List<Rgba>) {
        j.name(name).beginArray()
        for (c in colors) j.value(hexOf(c))
        j.endArray()
    }

    private fun readList(p: JsonPull): List<Rgba> {
        if (p.peek() != JsonPull.Token.BEGIN_ARRAY) {
            p.skipValue()
            return emptyList()
        }
        val out = ArrayList<Rgba>()
        p.beginArray()
        while (p.hasNext()) {
            if (p.peek() == JsonPull.Token.STRING) {
                Rgba.fromHex(p.nextString())?.let { out.add(it) }
            } else {
                p.skipValue()
            }
        }
        p.endArray()
        return out
    }
}
