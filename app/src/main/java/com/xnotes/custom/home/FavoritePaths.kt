package com.xnotes.custom.home

import org.json.JSONArray
import org.json.JSONObject

/** Chemins de notes favorites, relatifs à la racine, et leur fichier `.xnote/favorites.json`. */
object FavoritePaths {

    fun decode(text: String): List<String> = runCatching {
        val pins = JSONObject(text).optJSONArray("pins") ?: return emptyList()
        (0 until pins.length()).mapNotNull { i -> pins.optString(i).takeIf { it.isNotBlank() } }.distinct()
    }.getOrDefault(emptyList())

    fun encode(paths: List<String>): String =
        JSONObject().put("version", 1).put("pins", JSONArray(paths)).toString()

    /** Chemin sous la racine, ou null hors de l'arbre ou pour un identifiant opaque. */
    fun rel(rootId: String, docId: String): String? =
        docId.removePrefix("$rootId/").takeIf { docId.startsWith("$rootId/") && it.isNotEmpty() }

    fun toggle(paths: List<String>, path: String): List<String> =
        if (path in paths) paths.filter { it != path } else paths + path

    /** Suit un renommage ou un déplacement ; [to] null retire l'entrée et ce qu'elle contient. */
    fun moved(paths: List<String>, from: String, to: String?): List<String> {
        if (paths.none { it == from || it.startsWith("$from/") }) return paths
        return paths.mapNotNull { p ->
            when {
                p == from -> to
                p.startsWith("$from/") -> to?.let { it + p.removePrefix(from) }
                else -> p
            }
        }.distinct()
    }

    fun drop(paths: List<String>, from: String): List<String> =
        paths.filterNot { it == from || it.startsWith("$from/") }

    /** Corbeille et autres fichiers auxiliaires : le favori reste enregistré mais n'est pas listé. */
    fun hidden(path: String): Boolean = path == ".xnote" || path.startsWith(".xnote/")
}
