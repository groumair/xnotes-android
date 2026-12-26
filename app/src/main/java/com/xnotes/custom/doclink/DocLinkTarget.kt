package com.xnotes.custom.doclink

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Cible d'un lien entre notes : un fichier sous le dossier racine de l'explorateur,
 * à une page donnée. [path] est relatif (noms affichés, séparés par `/`) ;
 * [page] est l'index à partir de 0 ; [created] sert à retrouver le fichier
 * s'il a été renommé ou déplacé.
 */
data class DocLinkTarget(
    val path: String,
    val page: Int,
    val created: Long? = null,
) {
    fun toUri(): String = buildString {
        append(SCHEME)
        append(":?path=")
        append(encode(path))
        append("&page=")
        append(page.coerceAtLeast(0))
        created?.takeIf { it > 0L }?.let { append("&created=").append(it) }
    }

    companion object {
        const val SCHEME = "xnotes-doc"

        fun isDocLink(uri: String): Boolean =
            uri.trim().startsWith("$SCHEME:", ignoreCase = true)

        fun parse(uri: String): DocLinkTarget? {
            val trimmed = uri.trim()
            val prefix = "$SCHEME:"
            if (!trimmed.startsWith(prefix, ignoreCase = true)) return null
            val query = trimmed.substring(prefix.length).trimStart('/').removePrefix("?")
            if (query.isEmpty()) return null
            val params = LinkedHashMap<String, String>()
            for (part in query.split('&')) {
                if (part.isEmpty()) continue
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                val key = decode(part.substring(0, eq)) ?: continue
                val value = decode(part.substring(eq + 1)) ?: continue
                params[key] = value
            }
            val path = params["path"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val page = params["page"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val created = params["created"]?.toLongOrNull()?.takeIf { it > 0L }
            return DocLinkTarget(path, page, created)
        }

        internal fun encode(value: String): String =
            URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

        internal fun decode(value: String): String? = runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrNull()
    }
}
