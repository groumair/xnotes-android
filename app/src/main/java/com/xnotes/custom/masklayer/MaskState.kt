package com.xnotes.custom.masklayer

/**
 * Marqueur du calque masquable, porté par le [com.xnotes.core.tools.ToolConfig] d'un trait.
 *
 * [NONE] : encre normale. [SHOWN] / [HIDDEN] : annotation du calque, visible ou non.
 * Une valeur inconnue se lit comme [NONE], pour rester indulgent à l'ouverture.
 */
enum class MaskState(val id: String) {
    NONE("none"),
    SHOWN("shown"),
    HIDDEN("hidden");

    val hidden: Boolean get() = this == HIDDEN

    companion object {
        fun fromId(id: String?): MaskState = entries.firstOrNull { it.id == id } ?: NONE
    }
}
