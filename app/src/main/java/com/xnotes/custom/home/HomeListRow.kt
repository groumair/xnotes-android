package com.xnotes.custom.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.settings.ThumbShape
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.EntryMenuFor
import com.xnotes.ui.EntryThumb
import com.xnotes.ui.ExplorerBody
import com.xnotes.ui.OpenMark
import com.xnotes.ui.RowCheck
import com.xnotes.ui.SyncMark
import com.xnotes.ui.Tooltip
import com.xnotes.ui.codeTint
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.kindIcon
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeListRow(b: ExplorerBody, e: BrowseEntry) {
    val palette = LocalPalette.current
    val selecting = b.host.selecting()
    val selected = b.host.isSelected(e) || b.host.isDropTarget(e)
    val compact = b.view.compactRows
    val code = b.colorOf(e)?.let { codeTint(it, palette) }
    val kind = b.kind(e)
    val fg = (if (selected) palette.selectionForeground else palette.text).toComposeColor()
    val dim = if (selected) fg.copy(alpha = 0.72f) else palette.textDim.toComposeColor()
    val box = if (compact) 48.dp else 72.dp
    val titleSize = if (compact) HomeLook.listTitleCompact else HomeLook.listTitle
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (compact) 64.dp else 88.dp)
            .alpha(b.dim(e))
            .background(if (selected) palette.selectionBackground.toComposeColor() else Color.Transparent)
            .homePlaced(b, e)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { b.host.onClick(e) },
                onLongClick = if (e.isDir) ({ b.host.onLongClick(e) }) else null,
            )
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            RowCheck(b.host.isSelected(e))
            Spacer(Modifier.width(14.dp))
        }
        val shape = MaterialTheme.shapes.small
        if (e.isDir) {
            Box(Modifier.size(box).clip(shape)) {
                FolderGlyph(folderFill(b.colorOf(e)), papers = true, Modifier.fillMaxSize())
            }
        } else if (compact) {
            Box(Modifier.size(box).clip(shape).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
                Icon(kindIcon(kind), null, tint = code ?: dim, modifier = Modifier.size(22.dp))
            }
        } else {
            EntryThumb(b.editor, e, ThumbShape.TOP, Modifier.size(box).clip(shape).border(1.dp, palette.border.toComposeColor(), shape))
        }
        Row(Modifier.weight(1f).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f, fill = false)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OpenMark(b, e)
                    SyncMark(b, e)
                    Text(b.label(e), color = fg, fontSize = titleSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val where = b.whereOf?.invoke(e)
                if (where != null && !compact) Text(where, color = dim, fontSize = HomeLook.listWhere, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (code != null && !e.isDir) Box(Modifier.size(8.dp).clip(CircleShape).background(code))
            if (b.host.isPinned(e)) Icon(XnotesIcons.pin, stringResource(R.string.pinned_to_sidebar), tint = dim, modifier = Modifier.size(14.dp))
        }
        if (!selecting) {
            var open by remember { mutableStateOf(false) }
            Box {
                Tooltip(stringResource(R.string.more)) {
                    IconButton(onClick = { open = true }, modifier = Modifier.size(width = 40.dp, height = 36.dp)) {
                        Icon(XnotesIcons.more, stringResource(R.string.more_for, b.label(e)), tint = dim, modifier = Modifier.size(17.dp))
                    }
                }
                EntryMenuFor(b, e, open) { open = false }
            }
        } else Spacer(Modifier.width(40.dp))
    }
}
