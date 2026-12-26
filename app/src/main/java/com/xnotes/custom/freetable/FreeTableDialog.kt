package com.xnotes.custom.freetable

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.ui.ConfirmButtons
import com.xnotes.ui.MenuStepper
import com.xnotes.ui.PanelCard
import com.xnotes.ui.SheetDialog
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

/** Choix du nombre de lignes et de colonnes, avec un aperçu de la grille. */
@Composable
fun FreeTableDialog(onDismiss: () -> Unit, onInsert: (rows: Int, cols: Int) -> Unit) {
    var rows by remember { mutableIntStateOf(FreeTableSpec.DEFAULT_ROWS) }
    var cols by remember { mutableIntStateOf(FreeTableSpec.DEFAULT_COLS) }
    SheetDialog(
        title = stringResource(R.string.insert_table),
        onDismiss = onDismiss,
        width = 360.dp,
        gap = 8.dp,
        foot = {
            ConfirmButtons(stringResource(R.string.insert), onDismiss) { onInsert(rows, cols) }
        },
    ) {
        PanelCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Preview(rows, cols, Modifier.weight(1f).height(120.dp))
                Column(Modifier.width(128.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stepper(
                        stringResource(R.string.table_rows),
                        rows,
                        1,
                        FreeTableSpec.MAX_ROWS,
                    ) { rows = it }
                    Stepper(
                        stringResource(R.string.table_columns),
                        cols,
                        1,
                        FreeTableSpec.MAX_COLS,
                    ) { cols = it }
                }
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = LocalPalette.current.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1)
        MenuStepper(
            "$value",
            stringResource(R.string.decrease),
            stringResource(R.string.increase),
            Modifier.fillMaxWidth(),
            canLess = value > min,
            canMore = value < max,
            onLess = { onChange(value - 1) },
            onMore = { onChange(value + 1) },
        )
    }
}

@Composable
private fun Preview(rows: Int, cols: Int, modifier: Modifier) {
    val palette = LocalPalette.current
    val line = palette.textDim.toComposeColor()
    Canvas(modifier.clip(MaterialTheme.shapes.small).background(palette.bg.toComposeColor())) {
        val r = rows.coerceAtMost(8)
        val c = cols.coerceAtMost(8)
        val margin = 10.dp.toPx()
        val w = size.width - 2 * margin
        val h = size.height - 2 * margin
        val cw = w / c
        val rh = h / r
        val lw = 1.dp.toPx().coerceAtLeast(1f)
        for (i in 0..r) {
            val y = margin + i * rh
            drawLine(line, Offset(margin, y), Offset(margin + w, y), lw)
        }
        for (j in 0..c) {
            val x = margin + j * cw
            drawLine(line, Offset(x, margin), Offset(x, margin + h), lw)
        }
        drawRect(line, Offset(margin, margin), Size(w, h), style = Stroke(lw))
    }
}
