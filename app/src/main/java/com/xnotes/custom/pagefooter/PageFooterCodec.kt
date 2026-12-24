package com.xnotes.custom.pagefooter

import com.xnotes.format.JsonPull
import com.xnotes.format.JsonWrite

/** Reads and writes the document-level `footer` object. Defaults are omitted so old notes stay unchanged. */
object PageFooterCodec {

    internal fun write(j: JsonWrite, footer: PageFooter) {
        if (footer == PageFooter()) return
        j.name("footer").beginObject()
        j.name("enabled").value(footer.enabled)
        writeZone(j, "left", footer.left)
        writeZone(j, "right", footer.right)
        j.endObject()
    }

    internal fun read(p: JsonPull): PageFooter {
        if (p.peek() != JsonPull.Token.BEGIN_OBJECT) {
            p.skipValue()
            return PageFooter()
        }
        var enabled = false
        var left = FooterZone()
        var right = FooterZone()
        p.beginObject()
        while (p.hasNext()) {
            when (p.nextName()) {
                "enabled" -> enabled = boolOr(p, false)
                "left" -> left = readZone(p)
                "right" -> right = readZone(p)
                else -> p.skipValue()
            }
        }
        p.endObject()
        return PageFooter(enabled, left, right)
    }

    private fun writeZone(j: JsonWrite, name: String, zone: FooterZone) {
        j.name(name).beginObject()
        j.name("content").value(zone.content.id)
        if (zone.text.isNotEmpty()) j.name("text").value(zone.text)
        j.endObject()
    }

    private fun readZone(p: JsonPull): FooterZone {
        if (p.peek() != JsonPull.Token.BEGIN_OBJECT) {
            p.skipValue()
            return FooterZone()
        }
        var content = FooterContent.NONE
        var text = ""
        p.beginObject()
        while (p.hasNext()) {
            when (p.nextName()) {
                "content" -> content = FooterContent.fromId(stringOrNull(p))
                "text" -> text = PageFooters.clampText(stringOrNull(p).orEmpty())
                else -> p.skipValue()
            }
        }
        p.endObject()
        return FooterZone(content, text)
    }

    private fun boolOr(p: JsonPull, def: Boolean): Boolean = when (p.peek()) {
        JsonPull.Token.BOOLEAN -> p.nextBoolean()
        JsonPull.Token.STRING -> when (p.nextString().lowercase()) {
            "true" -> true
            "false" -> false
            else -> def
        }
        else -> {
            p.skipValue()
            def
        }
    }

    private fun stringOrNull(p: JsonPull): String? = when (p.peek()) {
        JsonPull.Token.STRING -> p.nextString()
        else -> {
            p.skipValue()
            null
        }
    }
}
