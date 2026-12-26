package com.xnotes.custom.home

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.core.model.Rgba
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor

/**
 * Favoris persistés dans `.xnote/favorites.json` à la racine des notes.
 * [FILTER] est la valeur sentinelle du filtre d'explorateur (jamais enregistrée).
 */
object Favorites {

    val FILTER = Rgba(0, 0, 0, 0)

    var paths by mutableStateOf<List<String>>(emptyList())
        private set

    private val lock = Any()
    private const val DIR = ".xnote"
    private const val FILE = "favorites.json"

    fun load(editor: Editor) {
        synchronized(lock) { paths = read(editor) }
    }

    fun contains(editor: Editor, uri: String): Boolean {
        val path = pathOf(editor, uri) ?: return false
        return path in paths
    }

    fun toggle(editor: Editor, uri: String): Boolean {
        val path = pathOf(editor, uri) ?: return false
        return synchronized(lock) {
            val next = FavoritePaths.toggle(read(editor), path)
            val ok = writeFile(editor, next)
            if (ok) paths = next
            ok
        }
    }

    fun moved(editor: Editor, oldUri: String, newUri: String) {
        val from = pathOf(editor, oldUri) ?: return
        val to = pathOf(editor, newUri)
        synchronized(lock) {
            val current = read(editor)
            val next = FavoritePaths.moved(current, from, to)
            if (next == current) return
            if (writeFile(editor, next)) paths = next
        }
    }

    fun drop(editor: Editor, uri: String) {
        val from = pathOf(editor, uri) ?: return
        synchronized(lock) {
            val current = read(editor)
            val next = FavoritePaths.drop(current, from)
            if (next == current) return
            if (writeFile(editor, next)) paths = next
        }
    }

    fun entriesOr(editor: Editor, root: String, color: Rgba, fallback: () -> List<BrowseEntry>): List<BrowseEntry> =
        if (color == FILTER) entries(editor, root) else fallback()

    private fun entries(editor: Editor, root: String): List<BrowseEntry> {
        val rootId = editor.browseRootDocId(root)
        val out = ArrayList<BrowseEntry>()
        val byParent = HashMap<String, List<BrowseEntry>>()
        for (path in paths) {
            if (FavoritePaths.hidden(path)) continue
            val parentId = if ('/' in path) "$rootId/${path.substringBeforeLast('/')}" else rootId
            val name = path.substringAfterLast('/')
            val kids = byParent.getOrPut(parentId) { editor.browseChildren(root, parentId) }
            kids.find { !it.isDir && it.name == name }?.let { out += it }
        }
        return out
    }

    private fun pathOf(editor: Editor, uri: String): String? {
        val root = editor.browseRoot ?: return null
        val docId = runCatching { editor.browseDocId(uri) }.getOrNull() ?: return null
        return FavoritePaths.rel(editor.browseRootDocId(root), docId)
    }

    private fun read(editor: Editor): List<String> {
        val root = editor.browseRoot ?: return emptyList()
        val tree = Uri.parse(root)
        val resolver = editor.view.context.applicationContext.contentResolver
        val side = childId(resolver, tree, editor.browseRootDocId(root), DIR, dir = true) ?: return emptyList()
        val fileId = childId(resolver, tree, side, FILE, dir = false) ?: return emptyList()
        val text = runCatching {
            resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, fileId))
                ?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return emptyList()
        return FavoritePaths.decode(text)
    }

    private fun writeFile(editor: Editor, next: List<String>): Boolean = runCatching {
        val root = editor.browseRoot ?: return@runCatching false
        val tree = Uri.parse(root)
        val resolver = editor.view.context.applicationContext.contentResolver
        val rootId = editor.browseRootDocId(root)
        val side = childId(resolver, tree, rootId, DIR, dir = true) ?: run {
            if (next.isEmpty()) return@runCatching true
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
            val made = DocumentsContract.createDocument(
                resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, DIR,
            ) ?: return@runCatching false
            DocumentsContract.getDocumentId(made)
        }
        var fileId = childId(resolver, tree, side, FILE, dir = false)
        if (fileId == null) {
            if (next.isEmpty()) return@runCatching true
            val dirUri = DocumentsContract.buildDocumentUriUsingTree(tree, side)
            val made = DocumentsContract.createDocument(resolver, dirUri, "application/octet-stream", FILE)
                ?: return@runCatching false
            fileId = DocumentsContract.getDocumentId(made)
        }
        val fileUri = DocumentsContract.buildDocumentUriUsingTree(tree, fileId)
        resolver.openOutputStream(fileUri, "wt")?.use { it.write(FavoritePaths.encode(next).toByteArray(Charsets.UTF_8)) }
            ?: return@runCatching false
        true
    }.getOrDefault(false)

    private fun childId(
        resolver: android.content.ContentResolver,
        tree: Uri,
        parentId: String,
        name: String,
        dir: Boolean,
    ): String? = runCatching {
        resolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId),
            arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val isDir = c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                if (isDir == dir && c.getString(0) == name) return@use c.getString(1)
            }
            null
        }
    }.getOrNull()
}
