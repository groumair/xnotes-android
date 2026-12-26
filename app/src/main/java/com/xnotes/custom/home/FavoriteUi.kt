package com.xnotes.custom.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor
import com.xnotes.ui.ExplorerBody
import com.xnotes.ui.MenuItem
import com.xnotes.ui.icons.XnotesIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val HeartRed = Color(0xFFE53935)

private val HeartFill: ImageVector by lazy {
    ImageVector.Builder(
        name = "heartFill",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(
            "M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78Z",
        ).toNodes(),
        fill = SolidColor(Color.White),
    ).build()
}

@Composable
internal fun FavoriteMark(b: ExplorerBody, e: BrowseEntry, gap: Dp = 7.dp) {
    if (e.isDir || e.cloud || !Favorites.contains(b.editor, e.documentUri)) return
    Icon(
        HeartFill, stringResource(R.string.favorites),
        tint = HeartRed,
        modifier = Modifier.padding(end = gap).size(14.dp),
    )
}

@Composable
fun FavoriteMenuItem(e: BrowseEntry, editor: Editor, onDone: () -> Unit) {
    if (e.isDir || e.cloud) return
    val scope = rememberCoroutineScope()
    val on = Favorites.contains(editor, e.documentUri)
    MenuItem(
        stringResource(if (on) R.string.favorite_remove else R.string.favorite_add),
        XnotesIcons.heart,
    ) {
        onDone()
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Favorites.toggle(editor, e.documentUri) }
            if (!ok) editor.say(editor.view.context.getString(R.string.favorite_failed))
        }
    }
}

internal fun favoriteRows(
    b: ExplorerBody,
    e: BrowseEntry,
    rest: (@Composable (() -> Unit) -> Unit)?,
): (@Composable (() -> Unit) -> Unit)? {
    if (e.isDir || e.cloud) return rest
    return { dismiss ->
        FavoriteMenuItem(e, b.editor, dismiss)
        rest?.invoke(dismiss)
    }
}
