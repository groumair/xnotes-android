package com.xnotes.custom.home

import android.content.Context
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.platform.JsonStore
import com.xnotes.settings.TileSize
import com.xnotes.ui.MenuRow
import com.xnotes.ui.NoTicks
import java.io.File
import kotlin.math.roundToInt

/** Taille des tuiles dossier, indépendante de celle des notes, dans `config/home.json`. */
object FolderSizes {
    var size by mutableStateOf(TileSize.M)
        private set

    private var loaded = false
    private val lock = Any()

    val width: Dp
        get() = when (size) {
            TileSize.XXS -> 72.dp
            TileSize.XS -> 88.dp
            TileSize.S -> 96.dp
            TileSize.M -> 104.dp
            TileSize.L -> 128.dp
            TileSize.XL -> 156.dp
        }

    fun ensure(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val id = store(context).read().optString("folder_size", TileSize.M.id)
            size = TileSize.fromId(id)
            loaded = true
        }
    }

    fun set(context: Context, next: TileSize) {
        size = next
        loaded = true
        val store = store(context)
        val o = store.read()
        o.put("version", 1)
        o.put("folder_size", next.id)
        store.write(o)
    }

    private fun store(context: Context) =
        JsonStore(File(File(context.applicationContext.filesDir, "config"), "home.json"))
}

@Composable
internal fun FolderSizeOption() {
    val context = LocalContext.current
    FolderSizes.ensure(context)
    val sizes = TileSize.entries
    MenuRow(stringResource(R.string.opt_folder_size)) {
        Slider(
            value = FolderSizes.size.ordinal.toFloat(),
            onValueChange = { v ->
                val next = sizes[v.roundToInt().coerceIn(0, sizes.lastIndex)]
                if (next != FolderSizes.size) FolderSizes.set(context, next)
            },
            valueRange = 0f..sizes.lastIndex.toFloat(),
            steps = sizes.size - 2,
            colors = NoTicks,
            modifier = Modifier.width(148.dp).height(32.dp),
        )
    }
}
