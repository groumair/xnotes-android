package com.xnotes.custom.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.settings.TileSize
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.ExplorerBody

/** Réglages visuels de l'accueil : puces masquées, très petites tuiles, hauteur de rangée. */
object HomeLook {
    const val hideSort = true
    const val hideGroup = true
    const val hideKind = true
    const val hideCounts = true

    fun tiny(size: TileSize): Boolean = size == TileSize.XXS

    fun chipHeight(timeline: Boolean, paste: Boolean, selecting: Boolean): Dp =
        if (timeline || paste || selecting) 48.dp else 0.dp

    val title: TextUnit = 26.sp
    val treeSection: TextUnit = 13.sp
    val treeItem: TextUnit = 16.5.sp
    val folderName: TextUnit = 14.sp
    val folderCount: TextUnit = 22.sp
    val folderMeta: TextUnit = 12.5.sp
    val listTitle: TextUnit = 19.sp
    val listTitleCompact: TextUnit = 17.sp
    val listWhere: TextUnit = 14.sp
    val crumb: TextUnit = 16.sp
}

/** Enregistre les coordonnées d'une tuile pour le glisser-déposer, comme l'explorateur d'origine. */
@Composable
internal fun Modifier.homePlaced(b: ExplorerBody, e: BrowseEntry): Modifier {
    DisposableEffect(e.documentUri) { onDispose { b.host.onPlaced(e, null) } }
    return onPlaced { b.host.onPlaced(e, it) }
}
