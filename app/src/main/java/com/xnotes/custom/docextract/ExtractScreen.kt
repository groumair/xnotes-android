package com.xnotes.custom.docextract

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xnotes.R
import com.xnotes.core.util.DocumentKind
import com.xnotes.ui.ButtonKind
import com.xnotes.ui.ConfirmButtons
import com.xnotes.ui.DialogField
import com.xnotes.ui.RoundButton
import com.xnotes.ui.SheetButton
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.panelColors
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ExtractScreen(
    preview: DocExtract.Preview,
    busy: Boolean,
    onBand: (ExtractBand) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalPalette.current
    val loaded = preview.loaded
    val band = preview.band
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var pageText by remember { mutableStateOf("1") }
    var typedUntil by remember { mutableStateOf(0L) }
    val firstVisible = listState.firstVisibleItemIndex
    LaunchedEffect(firstVisible) {
        if (System.currentTimeMillis() < typedUntil) return@LaunchedEffect
        pageText = "${firstVisible + 1}"
    }
    BackHandler(onBack = { if (!busy) onBack() })
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(palette.bg.toComposeColor())
                .windowInsetsPadding(WindowInsets.systemBars),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoundButton(XnotesIcons.prev, stringResource(R.string.back), enabled = !busy, onClick = onBack)
                Text(
                    DocumentKind.stripSuffix(preview.entry.name),
                    color = palette.text.toComposeColor(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                RoundButton(XnotesIcons.close, stringResource(R.string.cancel), enabled = !busy, onClick = onDismiss)
            }
            Text(
                stringResource(R.string.doc_extract_title),
                color = palette.textDim.toComposeColor(),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                DialogField(
                    value = pageText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        pageText = digits
                        typedUntil = System.currentTimeMillis() + 800
                        digits.toIntOrNull()?.let { n ->
                            if (n in 1..loaded.pageCount) scope.launch { listState.scrollToItem(n - 1) }
                        }
                    },
                    label = stringResource(R.string.doc_link_page_number),
                )
            }
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
            ) {
                val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val viewHpx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val scrollY = run {
                    var y = 0.0
                    val idx = listState.firstVisibleItemIndex.coerceIn(0, loaded.pageCount)
                    for (i in 0 until idx) y += loaded.aspects.getOrElse(i) { 0.0 }
                    y + listState.firstVisibleItemScrollOffset / widthPx
                }
                val viewBottom = scrollY + viewHpx / widthPx
                val latestBand = rememberUpdatedState(band)
                val latestScroll = rememberUpdatedState(scrollY)
                val handlePx = with(density) { 48.dp.roundToPx() }
                val edgePx = handlePx.toFloat()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    for (index in 0 until loaded.pageCount) {
                        item(key = index) {
                            val aspect = loaded.aspects.getOrElse(index) { 1.0 }
                            val heightDp = with(density) { (widthPx * aspect).toFloat().toDp() }
                            val renderH = (minOf(widthPx, 1080f) * aspect).roundToInt().coerceAtLeast(1)
                            ExtractPage(loaded, index, renderH, heightDp, band, Color.Black.copy(alpha = 0.45f), palette.accent.toComposeColor())
                        }
                    }
                }
                val topY = ((band.yOf(band.top) - scrollY) * widthPx).toFloat()
                val botY = ((band.yOf(band.bottom) - scrollY) * widthPx).toFloat()
                if (!busy && topY in -edgePx..(viewHpx + edgePx)) {
                    Handle(
                        modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (topY - handlePx / 2f).roundToInt()) },
                        label = stringResource(R.string.doc_extract_top),
                        accent = palette.accent.toComposeColor(),
                        onAccent = palette.onAccent.toComposeColor(),
                    ) { dy ->
                        val b = latestBand.value
                        onBand(b.moveTop(b.yOf(b.top) + dy / widthPx.toDouble()))
                        val y = ((latestBand.value.yOf(latestBand.value.top) - latestScroll.value) * widthPx).toFloat()
                        when {
                            y < edgePx -> scope.launch { listState.scrollBy(-edgePx / 3f) }
                            y > viewHpx - edgePx -> scope.launch { listState.scrollBy(edgePx / 3f) }
                        }
                    }
                }
                if (!busy && botY in -edgePx..(viewHpx + edgePx)) {
                    Handle(
                        modifier = Modifier.align(Alignment.TopStart).offset { IntOffset(0, (botY - handlePx / 2f).roundToInt()) },
                        label = stringResource(R.string.doc_extract_bottom),
                        accent = palette.accent.toComposeColor(),
                        onAccent = palette.onAccent.toComposeColor(),
                    ) { dy ->
                        val b = latestBand.value
                        onBand(b.moveBottom(b.yOf(b.bottom) + dy / widthPx.toDouble()))
                        val y = ((latestBand.value.yOf(latestBand.value.bottom) - latestScroll.value) * widthPx).toFloat()
                        when {
                            y < edgePx -> scope.launch { listState.scrollBy(-edgePx / 3f) }
                            y > viewHpx - edgePx -> scope.launch { listState.scrollBy(edgePx / 3f) }
                        }
                    }
                }
                PlaceHere(
                    visible = !band.onScreen(scrollY, viewBottom),
                    enabled = !busy,
                    onClick = { onBand(band.placeIn(scrollY, viewBottom)) },
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(panelColors().sheet)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (busy) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = palette.accent.toComposeColor(), strokeWidth = 3.dp)
                    }
                }
                ConfirmButtons(
                    stringResource(R.string.doc_extract_insert),
                    onCancel = onBack,
                    kind = ButtonKind.CONFIRM,
                    enabled = !busy && band.slices().isNotEmpty(),
                    onConfirm = onConfirm,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.PlaceHere(visible: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (!visible) return
    SheetButton(
        stringResource(R.string.doc_extract_place_here),
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun Handle(
    modifier: Modifier,
    label: String,
    accent: Color,
    onAccent: Color,
    onDragY: (Float) -> Unit,
) {
    Box(
        modifier
            .size(48.dp)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectDragGestures { change, amount ->
                    change.consume()
                    onDragY(amount.y)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(accent)
                .border(2.dp, onAccent, CircleShape),
        )
    }
}

@Composable
private fun ExtractPage(
    loaded: ExtractSource.Loaded,
    index: Int,
    renderH: Int,
    heightDp: Dp,
    band: ExtractBand,
    dim: Color,
    accent: Color,
) {
    val img by produceState<ImageBitmap?>(null, loaded, index, renderH) {
        value = loaded.preview(index, renderH)
    }
    Box(Modifier.fillMaxWidth().height(heightDp)) {
        val bitmap = img
        if (bitmap != null) {
            Image(bitmap, null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(LocalPalette.current.paper.toComposeColor()))
        }
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height
            val pageH = band.heights.getOrElse(index) { 1.0 }.coerceAtLeast(1e-9)
            val pageTop = band.start(index)
            val topLocal = ((band.yOf(band.top) - pageTop) / pageH * h).toFloat()
            val botLocal = ((band.yOf(band.bottom) - pageTop) / pageH * h).toFloat()
            if (topLocal > 0f) {
                drawRect(dim, Offset.Zero, Size(size.width, topLocal.coerceIn(0f, h)))
            }
            if (botLocal < h) {
                val y = botLocal.coerceIn(0f, h)
                drawRect(dim, Offset(0f, y), Size(size.width, h - y))
            }
            val stroke = 2.dp.toPx()
            if (band.top.page == index) {
                drawLine(accent, Offset(0f, topLocal), Offset(size.width, topLocal), strokeWidth = stroke)
            }
            if (band.bottom.page == index) {
                drawLine(accent, Offset(0f, botLocal), Offset(size.width, botLocal), strokeWidth = stroke)
            }
        }
    }
}
