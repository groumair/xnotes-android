package com.xnotes.custom.doclink

import android.provider.DocumentsContract
import com.xnotes.core.util.DocumentKind
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor

/** Recherche le fichier visé par un [DocLinkTarget] sous le dossier racine de l'explorateur. */
object DocLinkResolver {

    fun isLinkable(entry: BrowseEntry): Boolean {
        if (entry.cloud || entry.isDir) return false
        val kind = DocumentKind.ofName(entry.name) ?: return false
        return kind != DocumentKind.CANVAS
    }

    fun relativePath(editor: Editor, entry: BrowseEntry): String? {
        val root = editor.browseRoot ?: return null
        val rootId = editor.browseRootDocId(root)
        val folders = when {
            entry.parentDocId.isEmpty() || entry.parentDocId == rootId -> emptyList()
            else -> {
                val folderUri = DocumentsContract.buildDocumentUriUsingTree(
                    android.net.Uri.parse(root),
                    entry.parentDocId,
                ).toString()
                editor.folderChain(root, folderUri)?.map { it.second }
                    ?: return fromDocumentId(editor, rootId, entry)
            }
        }
        return (folders + entry.name).joinToString("/")
    }

    fun resolve(editor: Editor, target: DocLinkTarget): BrowseEntry? {
        val root = editor.browseRoot ?: return null
        val rootId = editor.browseRootDocId(root)
        lookupByPath(editor, root, rootId, target.path)?.let { return it }
        val created = target.created ?: return null
        val name = target.path.substringAfterLast('/')
        return lookupByCreated(editor, root, rootId, created, name)
    }

    private fun lookupByPath(editor: Editor, root: String, rootId: String, path: String): BrowseEntry? {
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        var parentId = rootId
        for (folder in parts.dropLast(1)) {
            val child = editor.browseChildren(root, parentId).firstOrNull { it.isDir && it.name == folder } ?: return null
            parentId = editor.browseDocId(child.documentUri)
        }
        val name = parts.last()
        return editor.browseChildren(root, parentId).firstOrNull { isLinkable(it) && it.name == name }
    }

    private fun lookupByCreated(
        editor: Editor,
        root: String,
        rootId: String,
        created: Long,
        name: String,
    ): BrowseEntry? {
        val matches = editor.filesUnder(root, rootId, recursive = true).files.filter { entry ->
            isLinkable(entry) && editor.createdOf(entry) == created
        }
        if (matches.size == 1) return matches.single()
        return matches.filter { it.name == name }.singleOrNull()
    }

    private fun fromDocumentId(editor: Editor, rootId: String, entry: BrowseEntry): String {
        val docId = editor.browseDocId(entry.documentUri)
        return if (docId.startsWith("$rootId/")) docId.removePrefix("$rootId/") else entry.name
    }
}
