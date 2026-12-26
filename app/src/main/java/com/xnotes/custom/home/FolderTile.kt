package com.xnotes.custom.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.settings.ThumbShape
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.CheckRing
import com.xnotes.ui.EntryMenuFor
import com.xnotes.ui.ExplorerBody
import com.xnotes.ui.SyncBadge
import com.xnotes.ui.Tooltip
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FolderShelf(b: ExplorerBody) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        b.folders.forEach { FolderTile(b, it) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FolderTile(b: ExplorerBody, e: BrowseEntry) {
    val context = LocalContext.current
    FolderSizes.ensure(context)
    val w = FolderSizes.width
    val palette = LocalPalette.current
    val selecting = b.host.selecting()
    val active = b.host.isSelected(e) || b.host.isDropTarget(e)
    val pulse = remember { Animatable(1f) }
    val pulsing = b.host.isPulsing(e)
    LaunchedEffect(pulsing) {
        if (pulsing) {
            pulse.animateTo(1.08f, tween(110))
            pulse.animateTo(1f, tween(160))
            b.host.onPulseDone(e)
        }
    }
    Column(
        Modifier
            .width(w)
            .scale(pulse.value)
            .alpha(b.dim(e))
            .homePlaced(b, e)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { b.host.onClick(e) },
                onLongClick = { b.host.onLongClick(e) },
            ),
    ) {
            FolderFace(
                b, e,
                Modifier.fillMaxWidth().aspectRatio(1.15f)
                    .then(if (active) Modifier.border(2.dp, palette.accent.toComposeColor(), MaterialTheme.shapes.medium) else Modifier),
                overlayMenu = !selecting && !HomeLook.tiny(b.view.tileSize),
                showTitle = true,
            )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FolderCard(b: ExplorerBody, e: BrowseEntry) {
    val context = LocalContext.current
    FolderSizes.ensure(context)
    val w = FolderSizes.width
    val palette = LocalPalette.current
    val selecting = b.host.selecting()
    val active = b.host.isSelected(e) || b.host.isDropTarget(e)
    val shape = MaterialTheme.shapes.medium
    Column(
        Modifier
            .alpha(b.dim(e))
            .homePlaced(b, e)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { b.host.onClick(e) },
                onLongClick = { b.host.onLongClick(e) },
            ),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(if (b.view.thumb == ThumbShape.PAGE) 100f / 141f else 1f)
                .clip(shape).background(palette.surface.toComposeColor())
                .border(if (active) 2.dp else 1.dp, if (active) palette.accent.toComposeColor() else palette.border.toComposeColor(), shape),
            contentAlignment = Alignment.Center,
        ) {
            FolderFace(
                b, e,
                Modifier.widthIn(max = w).fillMaxWidth(0.88f).aspectRatio(1.15f).padding(6.dp),
                overlayMenu = !selecting,
                showTitle = true,
            )
        }
        val meta = b.metaText(e)
        if (meta.isNotEmpty()) {
            Text(
                meta,
                color = palette.textDim.toComposeColor(),
                fontSize = HomeLook.folderMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 8.dp),
            )
        }
    }
}

/** Volet : bande du milieu (compteur + ⋮), titre en bas. Le haut du glyphe n'est pas recouvert. */
@Composable
private fun FolderFace(b: ExplorerBody, e: BrowseEntry, modifier: Modifier, overlayMenu: Boolean, showTitle: Boolean) {
    val fill = folderFill(b.colorOf(e))
    val ink = folderInk(fill)
    val count = b.counts[e.documentUri]
    val papers = count == null || count > 0
    val selecting = b.host.selecting()
    BoxWithConstraints(modifier) {
        val faceW = maxWidth
        val faceH = maxHeight
        FolderGlyph(fill, papers, Modifier.fillMaxSize())
        val barTop = faceH * 0.14f
        val barH = (faceH - barTop) * 0.42f
        Row(
            Modifier
                .align(Alignment.TopStart)
                .padding(top = barTop)
                .fillMaxWidth()
                .height(barH)
                .padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SyncBadge(b, e)
                count?.let {
                    Text(
                        "$it",
                        color = ink,
                        fontSize = if (faceW < 90.dp) 14.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            when {
                selecting -> CheckRing(b.host.isSelected(e))
                overlayMenu -> FolderMenu(b, e, ink, compact = true)
            }
        }
        if (showTitle) Text(
            b.label(e),
            color = ink,
            fontSize = HomeLook.folderName,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, bottom = faceH * 0.08f),
        )
    }
}

@Composable
private fun FolderMenu(b: ExplorerBody, e: BrowseEntry, tint: Color, modifier: Modifier = Modifier, compact: Boolean = false) {
    val w = if (compact) 28.dp else 32.dp
    val h = if (compact) 20.dp else 36.dp
    if (e.cloud && e.isDir) return Spacer(modifier.size(width = w, height = h))
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Tooltip(stringResource(R.string.more)) {
            if (compact) {
                Icon(
                    XnotesIcons.more, stringResource(R.string.more_for, b.label(e)), tint = tint,
                    modifier = Modifier.size(w, h).clip(MaterialTheme.shapes.extraSmall).clickable { open = true }.padding(2.dp),
                )
            } else {
                IconButton(onClick = { open = true }, modifier = Modifier.size(width = w, height = h)) {
                    Icon(XnotesIcons.more, stringResource(R.string.more_for, b.label(e)), tint = tint, modifier = Modifier.size(17.dp))
                }
            }
        }
        EntryMenuFor(b, e, open) { open = false }
    }
}
