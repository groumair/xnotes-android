package com.xnotes.custom.scratchpad

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.xnotes.R
import com.xnotes.core.tools.Tool
import com.xnotes.ui.Editor
import com.xnotes.ui.LocalToolbarCover
import com.xnotes.ui.Tooltip
import com.xnotes.ui.barPill
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.keepsTouches
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

/** Fenêtre flottante de brouillon, par-dessus la page du volet. */
@Composable
fun ScratchpadOverlay(editor: Editor) {
    val host = ScratchpadSession.hostOf(editor)
    val session = remember(host) { ScratchpadSession.of(host) }
    DisposableEffect(session) { onDispose { session.close() } }
    if (!session.isOpen) return
    BackHandler { session.close() }
    val palette = LocalPalette.current
    val cover = LocalToolbarCover.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(cover).padding(8.dp)) {
        val availW = maxWidth.value
        val availH = maxHeight.value
        val minW = minOf(ScratchpadSession.MIN_W, availW)
        val minH = minOf(ScratchpadSession.MIN_H, availH)
        val w = session.winW.coerceIn(minW, availW)
        val h = session.winH.coerceIn(minH, availH)
        val x = if (session.winX.isNaN()) (availW - w).coerceAtLeast(0f)
            else session.winX.coerceIn(0f, (availW - w).coerceAtLeast(0f))
        val y = if (session.winY.isNaN()) ((availH - h) / 2f).coerceAtLeast(0f)
            else session.winY.coerceIn(0f, (availH - h).coerceAtLeast(0f))
        SideEffect {
            session.winW = w
            session.winH = h
            session.winX = x
            session.winY = y
        }
        Box(
            Modifier
                .offset(x.dp, y.dp)
                .size(w.dp, h.dp)
                .barPill()
                .keepsTouches(),
        ) {
            AndroidView(
                factory = { ScratchpadView(it) },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.bind(
                        session,
                        documentOf = { ScratchpadSession.documentOf(host) },
                        fingerDraws = { editor.preferences.fingerDraws },
                        input = ScratchpadEraser.Input(
                            penButtonTool = {
                                if (editor.canvasOpen) editor.infinite.interaction.penButtonTool
                                else editor.controller.penButtonTool
                            },
                            penButton2Tool = {
                                if (editor.canvasOpen) editor.infinite.interaction.penButton2Tool
                                else editor.controller.penButton2Tool
                            },
                            hover = { editor.preferences.penButtonHover },
                            eraserConfig = { host.toolConfig(Tool.ERASER) },
                            zoom = { host.hostZoom },
                            cursorColor = { palette.textDim },
                        ),
                    )
                },
            )
            Tooltip(
                stringResource(R.string.scratchpad_close),
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(
                            remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { session.close() },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        XnotesIcons.close,
                        contentDescription = stringResource(R.string.scratchpad_close),
                        tint = palette.textDim.toComposeColor(),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .size(width = 48.dp, height = 24.dp)
                    .pointerInput(availW, availH) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val d = density.density
                            session.moveBy(drag.x / d, drag.y / d, availW, availH)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.textDim.toComposeColor()),
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp)
                    .pointerInput(availW, availH) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val d = density.density
                            session.resizeBy(drag.x / d, drag.y / d, availW, availH)
                        }
                    }
                    .drawBehind {
                        val c = palette.textDim.toComposeColor()
                        val inset = 8.dp.toPx()
                        val span = size.minDimension - inset
                        val origin = Offset(size.width - inset, size.height - inset)
                        for (i in 0..2) {
                            val o = i * 5.dp.toPx()
                            drawLine(c, Offset(origin.x - span + o, origin.y), Offset(origin.x, origin.y - span + o), strokeWidth = 2.dp.toPx())
                        }
                    },
            )
        }
    }
}
