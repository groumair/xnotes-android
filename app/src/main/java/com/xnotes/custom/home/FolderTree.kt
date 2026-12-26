package com.xnotes.custom.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object FolderTreeState {
    var tick by mutableIntStateOf(0)
        private set

    fun refresh() { tick++ }
}

@Composable
fun FolderTree(editor: Editor, currentDocId: String?, onOpen: (String) -> Unit) {
    val root = editor.browseRoot ?: return
    val tick = FolderTreeState.tick
    val treeVersion = editor.treeVersion
    val rootId = remember(root) { editor.browseRootDocId(root) }
    val folders by produceState(emptyList<BrowseEntry>(), root, tick, treeVersion) {
        value = withContext(Dispatchers.IO) { editor.browseChildren(root, rootId).filter { it.isDir } }
    }
    if (folders.isEmpty()) return
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.folder_tree),
            color = palette.textDim.toComposeColor(),
            fontSize = HomeLook.treeSection,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp),
        )
        folders.forEach { node ->
            FolderNode(editor, root, node, currentDocId, depth = 0, onOpen)
        }
    }
}

@Composable
private fun FolderNode(
    editor: Editor,
    root: String,
    node: BrowseEntry,
    currentDocId: String?,
    depth: Int,
    onOpen: (String) -> Unit,
) {
    val id = remember(node.documentUri) { runCatching { editor.browseDocId(node.documentUri) }.getOrNull().orEmpty() }
    val onPath = currentDocId != null && id.isNotEmpty() && (currentDocId == id || currentDocId.startsWith("$id/"))
    var expanded by remember(id) { mutableStateOf(onPath) }
    LaunchedEffect(onPath) { if (onPath) expanded = true }
    val tick = FolderTreeState.tick
    val treeVersion = editor.treeVersion
    val children by produceState(emptyList<BrowseEntry>(), id, tick, treeVersion) {
        value = if (id.isEmpty()) emptyList()
        else withContext(Dispatchers.IO) { editor.browseChildren(root, id).filter { it.isDir } }
    }
    val hasKids = children.isNotEmpty()
    val palette = LocalPalette.current
    val selected = currentDocId != null && currentDocId == id
    val fill = folderFill(node.color)
    val shape = MaterialTheme.shapes.large
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .height(44.dp)
            .clip(shape)
            .background(if (selected) palette.selectionBackground.toComposeColor() else Color.Transparent)
            .clickable { onOpen(node.documentUri) }
            .padding(start = 4.dp + 12.dp * depth, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasKids) {
            IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (expanded) XnotesIcons.chevronDown else XnotesIcons.next,
                    stringResource(if (expanded) R.string.folder_collapse else R.string.folder_expand),
                    tint = (if (selected) palette.selectionForeground else palette.textDim).toComposeColor(),
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            Spacer(Modifier.size(32.dp))
        }
        Icon(
            XnotesIcons.folder, null,
            tint = if (selected) palette.selectionForeground.toComposeColor() else fill,
            modifier = Modifier.size(18.dp),
        )
        Text(
            node.name,
            color = (if (selected) palette.selectionForeground else palette.text).toComposeColor(),
            fontSize = HomeLook.treeItem,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp).weight(1f),
        )
    }
    if (expanded && hasKids) {
        children.forEach { child ->
            FolderNode(editor, root, child, currentDocId, depth + 1, onOpen)
        }
    }
}
