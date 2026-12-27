package com.xnotes.custom.notestyle

import com.xnotes.core.model.Rgba
import com.xnotes.core.tools.InkPalette
import org.json.JSONArray
import org.json.JSONObject

/**
 * Les pastilles de la barre, propres à une note : une liste par thème, quinze emplacements,
 * comme [InkPalette]. Immuable : une recoloration remplace l'objet entier.
 */
data class QuickColors(
    val dark: List<Rgba>,
    val light: List<Rgba>,
) {
    fun of(darkTheme: Boolean): List<Rgba> = if (darkTheme) dark else light

    fun with(index: Int, color: Rgba, darkTheme: Boolean): QuickColors {
        if (index !in 0 until InkPalette.MAX_SWATCHES) return this
        val next = (if (darkTheme) dark else light).toMutableList().also { it[index] = color }
        return if (darkTheme) filled(next, light) else filled(dark, next)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("dark", JSONArray().apply { dark.forEach { put(hexOf(it)) } })
        .put("light", JSONArray().apply { light.forEach { put(hexOf(it)) } })

    companion object {
        fun filled(dark: List<Rgba>, light: List<Rgba>): QuickColors = QuickColors(
            pad(dark, InkPalette.dark),
            pad(light, InkPalette.light),
        )

        /** [toolbar] est le thème affiché ; [other] est son pendant. */
        fun of(toolbar: List<Rgba>, other: List<Rgba>, swatchesDark: Boolean): QuickColors =
            if (swatchesDark) filled(toolbar, other) else filled(other, toolbar)

        fun fromJson(o: JSONObject?): QuickColors? {
            if (o == null) return null
            val dark = hexList(o.optJSONArray("dark"))
            val light = hexList(o.optJSONArray("light"))
            if (dark.isEmpty() && light.isEmpty()) return null
            return filled(dark, light)
        }

        private fun pad(colors: List<Rgba>, presets: List<Rgba>): List<Rgba> =
            (colors + presets.drop(colors.size)).take(InkPalette.MAX_SWATCHES)

        private fun hexList(a: JSONArray?): List<Rgba> {
            if (a == null) return emptyList()
            return (0 until a.length()).mapNotNull { Rgba.fromHex(a.optString(it, "")) }
        }
    }
}

/** `#aarrggbb`, que [Rgba.fromHex] relit avec son opacité. */
internal fun hexOf(c: Rgba): String = "#" + c.toArgb().toUInt().toString(16).padStart(8, '0')
