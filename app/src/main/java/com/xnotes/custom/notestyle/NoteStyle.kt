package com.xnotes.custom.notestyle

import com.xnotes.core.model.PageMargins
import com.xnotes.core.model.Rgba
import com.xnotes.custom.pagefooter.FooterContent
import com.xnotes.custom.pagefooter.FooterZone
import com.xnotes.custom.pagefooter.PageFooter
import com.xnotes.custom.pagefooter.PageFooters
import org.json.JSONObject

/**
 * Ce qu'une note neuve reçoit en plus du [com.xnotes.core.model.PageStyle] déjà enregistré :
 * marges, pied de page, et pastilles rapides. Le modèle et la couleur de page restent dans
 * [com.xnotes.settings.Settings.newNoteStyle].
 */
data class NoteStyle(
    val margins: PageMargins = PageMargins(),
    val footer: PageFooter = PageFooter(),
    val quickColors: QuickColors? = null,
) {
    val isEmpty: Boolean
        get() = margins.isEmpty && footer == PageFooter() && quickColors == null

    fun toJson(): JSONObject = JSONObject()
        .apply { if (!margins.isEmpty) put("margins", marginsJson(margins)) }
        .apply { if (footer != PageFooter()) put("footer", footerJson(footer)) }
        .apply { quickColors?.let { put("quick_colors", it.toJson()) } }

    companion object {
        fun fromJson(o: JSONObject?): NoteStyle {
            if (o == null) return NoteStyle()
            return NoteStyle(
                margins = margins(o.optJSONObject("margins")),
                footer = footer(o.optJSONObject("footer")),
                quickColors = QuickColors.fromJson(o.optJSONObject("quick_colors")),
            )
        }

        private fun marginsJson(m: PageMargins) = JSONObject()
            .apply { m.left?.let { put("left", it) } }
            .apply { m.top?.let { put("top", it) } }
            .apply { m.right?.let { put("right", it) } }
            .apply { m.bottom?.let { put("bottom", it) } }
            .apply { m.color?.let { put("color", hexOf(it)) } }

        private fun margins(o: JSONObject?): PageMargins {
            if (o == null) return PageMargins()
            fun edge(key: String) = if (o.has(key)) o.optDouble(key).takeIf { it.isFinite() }?.coerceIn(0.0, PageMargins.MAX) else null
            return PageMargins(
                left = edge("left"),
                top = edge("top"),
                right = edge("right"),
                bottom = edge("bottom"),
                color = Rgba.fromHex(o.optString("color")),
            )
        }

        private fun footerJson(f: PageFooter) = JSONObject()
            .put("enabled", f.enabled)
            .put("left", zoneJson(f.left))
            .put("right", zoneJson(f.right))

        private fun zoneJson(z: FooterZone) = JSONObject()
            .put("content", z.content.id)
            .apply { if (z.text.isNotEmpty()) put("text", z.text) }

        private fun footer(o: JSONObject?): PageFooter {
            if (o == null) return PageFooter()
            return PageFooter(
                enabled = o.optBoolean("enabled", false),
                left = zone(o.optJSONObject("left")),
                right = zone(o.optJSONObject("right")),
            )
        }

        private fun zone(o: JSONObject?): FooterZone {
            if (o == null) return FooterZone()
            return FooterZone(
                content = FooterContent.fromId(o.optString("content")),
                text = PageFooters.clampText(o.optString("text")),
            )
        }
    }
}
