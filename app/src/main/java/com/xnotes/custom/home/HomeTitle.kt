package com.xnotes.custom.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.core.model.Rgba
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

object HomeTitle {
    fun shows(recent: Boolean, filter: Rgba?): Boolean =
        !recent && (filter == null || filter == Favorites.FILTER)

    @Composable
    operator fun invoke(
        rootName: String,
        crumbs: List<String>,
        filter: Rgba?,
        onHome: () -> Unit,
        onOpenCrumb: (Int) -> Unit,
    ) {
        val palette = LocalPalette.current
        when {
            filter == Favorites.FILTER -> TitleText(stringResource(R.string.favorites))
            crumbs.isEmpty() -> TitleText(rootName)
            else -> Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    XnotesIcons.home, stringResource(R.string.home),
                    tint = palette.accent.toComposeColor(),
                    modifier = Modifier.size(20.dp).clip(MaterialTheme.shapes.extraSmall).clickable(onClick = onHome),
                )
                Spacer(Modifier.width(8.dp))
                PathCrumb(rootName, current = false, onClick = onHome)
                crumbs.forEachIndexed { i, name ->
                    Text("/", color = palette.textDim.toComposeColor(), fontSize = HomeLook.crumb, modifier = Modifier.padding(horizontal = 4.dp))
                    PathCrumb(name, current = i == crumbs.lastIndex) { onOpenCrumb(i) }
                }
            }
        }
    }
}

@Composable
private fun TitleText(title: String) {
    Text(
        title,
        color = LocalPalette.current.text.toComposeColor(),
        fontSize = HomeLook.title,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PathCrumb(text: String, current: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Text(
        text,
        color = (if (current) palette.text else palette.textDim).toComposeColor(),
        fontSize = HomeLook.crumb,
        fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
        maxLines = 1,
        modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 2.dp),
    )
}
