package com.xnotes.custom.pagefooter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.ui.ChoiceMenuItem
import com.xnotes.ui.DropdownMenu
import com.xnotes.ui.Editor
import com.xnotes.ui.NativeField
import com.xnotes.ui.PanelCaption
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

/** Styles-page footer controls: a switch, one menu per zone, and a field when the zone is custom text. */
@Composable
fun PageFooterCard(editor: Editor) {
    if (editor.openIsPdf) return
    var footer by remember(editor.state.document) { mutableStateOf(editor.state.document.footer) }
    fun apply(next: PageFooter) {
        footer = next
        PageFooterController.apply(editor, next)
    }

    Spacer(Modifier.height(16.dp))
    PanelCaption(stringResource(R.string.caption_page_footer))
    Row(
        Modifier.fillMaxWidth().height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.page_footer_enabled),
            color = LocalPalette.current.text.toComposeColor(),
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = footer.enabled, onCheckedChange = { apply(footer.copy(enabled = it)) })
    }
    ZoneEditor(stringResource(R.string.page_footer_left), footer.left) { apply(footer.copy(left = it)) }
    Spacer(Modifier.height(10.dp))
    ZoneEditor(stringResource(R.string.page_footer_right), footer.right) { apply(footer.copy(right = it)) }
}

@Composable
internal fun ZoneEditor(label: String, zone: FooterZone, onChange: (FooterZone) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = palette.textDim.toComposeColor(), fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        ContentMenu(zone.content) { onChange(zone.copy(content = it)) }
        if (zone.content == FooterContent.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            val shape = MaterialTheme.shapes.small
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(shape)
                    .background(palette.bg.toComposeColor())
                    .border(1.dp, palette.border.toComposeColor(), shape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                NativeField(
                    value = zone.text,
                    onText = { onChange(zone.copy(text = PageFooters.clampText(it))) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLen = PageFooters.MAX_TEXT,
                    textSp = 14f,
                )
            }
        }
    }
}

@Composable
private fun ContentMenu(content: FooterContent, onSelect: (FooterContent) -> Unit) {
    val palette = LocalPalette.current
    var expanded by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.small
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(shape)
                .background(palette.bg.toComposeColor())
                .border(1.dp, palette.border.toComposeColor(), shape)
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(start = 14.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(content.labelRes()), color = palette.text.toComposeColor(), fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Icon(XnotesIcons.chevronDown, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (choice in FooterContent.entries) {
                ChoiceMenuItem(choice == content, onClick = { onSelect(choice); expanded = false }) { fg ->
                    Text(stringResource(choice.labelRes()), color = fg)
                }
            }
        }
    }
}

private fun FooterContent.labelRes(): Int = when (this) {
    FooterContent.NONE -> R.string.page_footer_none
    FooterContent.TITLE -> R.string.page_footer_title
    FooterContent.DATE -> R.string.page_footer_date
    FooterContent.CUSTOM -> R.string.page_footer_custom
    FooterContent.PAGE_NUMBER -> R.string.page_footer_page_number
}
