package com.xnotes.custom.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.core.model.Rgba
import com.xnotes.ui.ColorPickerPanel
import com.xnotes.ui.ConfirmButtons
import com.xnotes.ui.MenuItem
import com.xnotes.ui.SheetDialog
import com.xnotes.ui.icons.XnotesIcons

/**
 * Dans le menu « Colour code », ouvre le sélecteur HSV / spectre déjà utilisé ailleurs.
 * La couleur n'est posée sur le dossier qu'après Apply ; un relâchement sur le spectre
 * ne fait qu'actualiser l'aperçu. Fermer (Cancel ou clic hors du dialogue) annule.
 */
object FolderColorPicker {

    @Composable
    fun SpectrumRow(onPick: (Rgba?) -> Unit) {
        var open by remember { mutableStateOf(false) }
        Box {
            MenuItem(stringResource(R.string.colour_code_custom), XnotesIcons.palette, more = true) { open = true }
            if (open) {
                SheetDialog(
                    title = stringResource(R.string.colour_code_custom),
                    onDismiss = { open = false },
                    width = 320.dp,
                    gap = 8.dp,
                ) {
                    ColorPickerPanel(
                        initial = null,
                        recents = emptyList(),
                        onPick = { },
                    ) { current ->
                        ConfirmButtons(stringResource(R.string.apply), onCancel = { open = false }) {
                            open = false
                            onPick(current)
                        }
                    }
                }
            }
        }
    }
}
