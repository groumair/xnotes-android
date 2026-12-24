package com.xnotes.custom.masklayer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.ui.Editor
import com.xnotes.ui.LocalToolbarCover
import com.xnotes.ui.Tooltip
import com.xnotes.ui.barPill
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.keepsTouches
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

/** Bouton œil du mode lecture seule, visible seulement si la note a des traits masquables. */
@Composable
fun MaskLayerReadingButton(editor: Editor) {
    if (!editor.readOnly) return
    val version = editor.contentVersion
    val hasMaskable = remember(version) { MaskLayer.hasMaskable(editor) }
    if (!hasMaskable) return
    val hidden = MaskLayer.isHidden(editor)
    val label = stringResource(if (hidden) R.string.mask_layer_show else R.string.mask_layer_hide)
    val palette = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        Tooltip(
            label,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(LocalToolbarCover.current)
                .padding(end = 12.dp),
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .barPill()
                    .keepsTouches()
                    .clip(CircleShape)
                    .clickable(
                        remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { MaskLayer.toggleVisibility(editor) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (hidden) XnotesIcons.eyeOff else XnotesIcons.eye,
                    contentDescription = label,
                    tint = palette.textDim.toComposeColor(),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
