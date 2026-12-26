package com.xnotes.custom.doclink

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.settings.ThumbShape
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.ButtonKind
import com.xnotes.ui.ConfirmButtons
import com.xnotes.ui.Crumb
import com.xnotes.ui.DialogField
import com.xnotes.ui.Editor
import com.xnotes.ui.EmptyNote
import com.xnotes.ui.EntryThumb
import com.xnotes.ui.PanelCard
import com.xnotes.ui.SheetButton
import com.xnotes.ui.SheetDialog
import com.xnotes.ui.ThumbImage
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor
import com.xnotes.core.util.DocumentKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val LIST_HEIGHT = 300.dp
private const val PREVIEW_PAGES = 24

@Composable
fun DocLinkPicker(editor: Editor, onDismiss: () -> Unit, onPick: (BrowseEntry, Int) -> Unit) {
    var picked by remember { mutableStateOf<BrowseEntry?>(null) }
    val entry = picked
    if (entry == null) {
        DocumentPicker(editor, onDismiss = onDismiss, onPick = { picked = it })
    } else {
        PageStep(
            editor,
            entry,
            onBack = { picked = null },
            onDismiss = onDismiss,
            onConfirm = { page -> onPick(entry, page) },
        )
    }
}

@Composable
internal fun DocumentPicker(
    editor: Editor,
    onDismiss: () -> Unit,
    onPick: (BrowseEntry) -> Unit,
) {
    val root = editor.browseRoot
    if (root == null) {
        SheetDialog(
            title = stringResource(R.string.doc_link_pick_document),
            onDismiss = onDismiss,
            width = 400.dp,
            text = stringResource(R.string.doc_link_no_folder),
            foot = { SheetButton(stringResource(R.string.cancel), Modifier.fillMaxWidth(), onClick = onDismiss) },
        )
        return
    }
    DocumentStep(editor, root, onPick = onPick, onDismiss = onDismiss)
}

@Composable
private fun DocumentStep(
    editor: Editor,
    root: String,
    onPick: (BrowseEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPalette.current
    val rootId = remember(root) { editor.browseRootDocId(root) }
    val path = remember { mutableStateListOf<Pair<String, String>>() }
    val here = path.lastOrNull()?.first ?: rootId
    var query by remember { mutableStateOf("") }
    val rootName by produceState(editor.cachedRootName(root) ?: stringResource(R.string.folder), root) {
        value = withContext(Dispatchers.IO) { editor.browseRootName(root) } ?: value
    }
    val searching = query.trim().isNotEmpty()
    val children by produceState(editor.cachedChildren(root, here), root, here) {
        value = withContext(Dispatchers.IO) { editor.browseChildren(root, here) }
    }
    val results by produceState<List<BrowseEntry>?>(null, root, here, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            value = emptyList()
            return@produceState
        }
        value = null
        delay(250)
        value = withContext(Dispatchers.IO) { editor.searchNotes(root, here, needle) }
    }
    val listed = if (searching) results else children
    val folders = if (searching) emptyList() else listed.orEmpty().filter { it.isDir }
    val files = listed.orEmpty().filter { DocLinkResolver.isLinkable(it) }
    BackHandler(enabled = path.isNotEmpty() || searching) {
        if (searching) query = "" else path.removeAt(path.lastIndex)
    }
    SheetDialog(
        title = stringResource(R.string.doc_link_pick_document),
        onDismiss = onDismiss,
        width = 400.dp,
        foot = { SheetButton(stringResource(R.string.cancel), Modifier.fillMaxWidth(), onClick = onDismiss) },
    ) {
        DialogField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.doc_link_search),
        )
        if (!searching) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Crumb("${rootName}/", current = path.isEmpty()) { path.clear() }
                path.forEachIndexed { i, (_, name) ->
                    Crumb("$name/", current = i == path.lastIndex) {
                        while (path.size > i + 1) path.removeAt(path.lastIndex)
                    }
                }
            }
        }
        PanelCard(Modifier.height(LIST_HEIGHT), padding = PaddingValues(6.dp)) {
            when {
                listed == null -> EmptyNote(stringResource(R.string.loading), Modifier.fillMaxHeight())
                folders.isEmpty() && files.isEmpty() -> EmptyNote(stringResource(R.string.doc_link_empty), Modifier.fillMaxHeight())
                else -> LazyColumn(Modifier.fillMaxWidth()) {
                    lazyItems(folders, key = { it.documentUri }) { folder ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { path.add(editor.browseDocId(folder.documentUri) to folder.name) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(XnotesIcons.folder, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                            Text(folder.name, color = palette.text.toComposeColor(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Icon(XnotesIcons.next, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(16.dp))
                        }
                    }
                    lazyItems(files, key = { it.documentUri }) { file ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onPick(file) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            EntryThumb(
                                editor, file, ThumbShape.PAGE,
                                Modifier.size(36.dp, 48.dp).clip(RoundedCornerShape(2.dp)).border(1.dp, palette.paperBorder.toComposeColor(), RoundedCornerShape(2.dp)),
                            )
                            Text(
                                DocumentKind.stripSuffix(file.name),
                                color = palette.text.toComposeColor(),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageStep(
    editor: Editor,
    entry: BrowseEntry,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val palette = LocalPalette.current
    val density = LocalDensity.current
    val heightPx = with(density) { 87.dp.roundToPx() }
    val pages by produceState(1, entry.documentUri) {
        val open = DocLinks.paneShowing(editor, entry.documentUri)
        value = if (open != null) {
            open.state.document.pages.size.coerceAtLeast(1)
        } else {
            withContext(Dispatchers.IO) { DocLinks.pageCount(editor, entry) }
        }
    }
    var selected by remember { mutableIntStateOf(0) }
    var pageText by remember { mutableStateOf("1") }
    fun select(index: Int) {
        val i = index.coerceIn(0, (pages - 1).coerceAtLeast(0))
        selected = i
        pageText = "${i + 1}"
    }
    LaunchedEffect(pages) { select(selected) }
    val thumbs by produceState<List<ImageBitmap?>>(emptyList(), entry.documentUri, pages, editor.thumbnailVersion) {
        val n = minOf(PREVIEW_PAGES, pages)
        val open = DocLinks.paneShowing(editor, entry.documentUri)
        value = if (open != null) {
            val docPages = open.state.document.pages
            (0 until minOf(n, docPages.size)).map { i -> open.pageThumbnail(docPages[i], heightPx) }
        } else {
            editor.pageStrip(entry.documentUri, entry.name, n, heightPx)
        }
    }
    BackHandler(onBack = onBack)
    SheetDialog(
        title = stringResource(R.string.doc_link_pick_page),
        onDismiss = onDismiss,
        width = 400.dp,
        text = DocumentKind.stripSuffix(entry.name),
        foot = {
            ConfirmButtons(
                stringResource(R.string.doc_link_insert),
                onCancel = onBack,
                kind = ButtonKind.CONFIRM,
                enabled = pages > 0 && selected in 0 until pages,
            ) { onConfirm(selected) }
        },
    ) {
        DialogField(
            value = pageText,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(4)
                pageText = digits
                digits.toIntOrNull()?.let { n -> if (n in 1..pages) selected = n - 1 }
            },
            label = stringResource(R.string.doc_link_page_number),
        )
        PanelCard(Modifier.height(LIST_HEIGHT), padding = PaddingValues(6.dp)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                gridItems(List(pages) { it }, key = { it }) { index ->
                    val on = index == selected
                    Column(
                        Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable { select(index) }
                            .padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val shape = RoundedCornerShape(2.dp)
                        val frame = Modifier
                            .fillMaxWidth()
                            .aspectRatio(100f / 141f)
                            .clip(shape)
                            .border(1.dp, if (on) palette.accent.toComposeColor() else palette.paperBorder.toComposeColor(), shape)
                        if (index < PREVIEW_PAGES) {
                            Box(frame) {
                                ThumbImage(thumbs.getOrNull(index), whole = true, Modifier.fillMaxWidth().fillMaxHeight())
                            }
                        } else {
                            Box(frame.background(palette.paper.toComposeColor()))
                        }
                        Text(
                            "${index + 1}",
                            color = (if (on) palette.accent else palette.textDim).toComposeColor(),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}
