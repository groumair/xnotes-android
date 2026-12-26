package com.xnotes.custom.pagefooter

/** What a footer zone shows. A later kind is one more value, then its text and its label. */
enum class FooterContent(val id: String) {
    NONE("none"),
    TITLE("title"),
    DATE("date"),
    CUSTOM("custom"),
    PAGE_NUMBER("page_number");

    companion object {
        fun fromId(id: String?): FooterContent = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/** One side of the footer: the kind of text, and the custom words when [content] is [FooterContent.CUSTOM]. */
data class FooterZone(val content: FooterContent = FooterContent.NONE, val text: String = "")

/** The note's footer: off by default, kept even while off so turning it back on restores the choices. */
data class PageFooter(
    val enabled: Boolean = false,
    val left: FooterZone = FooterZone(),
    val right: FooterZone = FooterZone(),
)
