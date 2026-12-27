package com.xnotes.custom.notestyle

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xnotes.R
import com.xnotes.core.model.Orientation
import com.xnotes.core.model.PageEdge
import com.xnotes.core.model.PageSize
import com.xnotes.core.model.PageStyle
import com.xnotes.core.model.PageTemplates
import com.xnotes.core.model.Rgba
import com.xnotes.core.template.TemplateKind
import com.xnotes.custom.pagefooter.ZoneEditor
import com.xnotes.settings.Preferences
import com.xnotes.settings.SwatchRole
import com.xnotes.ui.ColorDot
import com.xnotes.ui.ColorOrNone
import com.xnotes.ui.Editor
import com.xnotes.ui.PageColorGridPopup
import com.xnotes.ui.PrefGroup
import com.xnotes.ui.PrefItem
import com.xnotes.ui.PrefLabel
import com.xnotes.ui.PrefTextButton
import com.xnotes.ui.PrefsState
import com.xnotes.ui.TemplateDrawing
import com.xnotes.ui.TemplateGrid
import com.xnotes.ui.TemplateLibraryUi
import com.xnotes.ui.controlItem
import com.xnotes.ui.labelRes
import com.xnotes.ui.sliderItem
import com.xnotes.ui.switchItem
import com.xnotes.ui.theme.toComposeColor
import kotlin.math.roundToInt

/** La section «Paramètres → Nouvelles notes` qui édite le style appliqué à chaque note neuve. */
object NoteStylePreferences {

    fun reset(editor: Editor): NoteStyle {
        editor.saveNewNoteStyle(PageStyle())
        return NoteStyle()
    }

    @Composable
    internal fun groups(s: PrefsState): List<PrefGroup> {
        val editor = s.editor
        val p = s.prefs
        val style = p.noteStyle
        val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) editor.importTemplate(uri)
        }
        val libraryVersion = TemplateLibraryUi.version
        val choices = remember(libraryVersion) { editor.templateChoices(TemplateKind.PAGE) }
        val pageStyle = editor.newNoteStyle
        val paper = pageStyle.pageColor ?: editor.palette.paper
        val pageMm = pageMm(p)
        fun drawing(e: com.xnotes.platform.TemplateLibrary.Entry): TemplateDrawing {
            val key = pageStyle.template ?: PageTemplates.NONE
            return TemplateDrawing.inStrip(e, pageStyle, key, null, null, paper, PageSize.DEFAULT_DPI)
        }
        fun setStyle(next: NoteStyle) {
            val cur = s.prefs
            if (next != cur.noteStyle) s.update(cur.copy(noteStyle = next))
        }
        return listOf(
            PrefGroup(
                listOf(
                    PrefItem(stringResource(R.string.caption_page_colour), stringResource(R.string.pref_default_page_colour_desc)) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PrefLabel(
                                    stringResource(R.string.caption_page_colour),
                                    stringResource(R.string.pref_default_page_colour_desc),
                                    modifier = Modifier.weight(1f),
                                )
                                ColorOrNone(
                                    stringResource(R.string.pref_theme),
                                    pageStyle.pageColor,
                                    editor.swatches(SwatchRole.PAPER).first(),
                                    { editor.saveNewNoteStyle(editor.newNoteStyle.copy(pageColor = it)) },
                                ) { dismiss, pick -> PageColorGridPopup(pageStyle.pageColor, dismiss, pick) }
                            }
                        }
                    },
                    PrefItem(stringResource(R.string.caption_template), searchable = false) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PrefLabel(stringResource(R.string.caption_template))
                            TemplateGrid(
                                entries = choices,
                                selected = pageStyle.template,
                                withDefault = false,
                                inheritedKey = PageTemplates.NONE,
                                paper = paper,
                                pageMm = pageMm,
                                drawing = ::drawing,
                                onSelect = { editor.saveNewNoteStyle(editor.newNoteStyle.withTemplate(it, PageTemplates.NONE)) },
                                onImport = { import.launch(arrayOf("*/*")) },
                                onRemove = { editor.removeTemplate(it) },
                                onKeep = { editor.keepNoteTemplate(it) },
                            )
                        }
                    },
                ),
                caption = stringResource(R.string.pref_default_note_style),
                info = stringResource(R.string.pref_default_note_style_desc),
            ),
            PrefGroup(
                listOf(
                    marginSlider(s, PageEdge.LEFT),
                    marginSlider(s, PageEdge.TOP),
                    marginSlider(s, PageEdge.RIGHT),
                    marginSlider(s, PageEdge.BOTTOM),
                    controlItem(stringResource(R.string.caption_colour)) {
                        ColorOrNone(
                            stringResource(R.string.default_choice),
                            style.margins.color,
                            editor.swatches(SwatchRole.PAPER).first(),
                            { c -> setStyle(s.prefs.noteStyle.copy(margins = s.prefs.noteStyle.margins.copy(color = c))) },
                        ) { dismiss, pick -> PageColorGridPopup(style.margins.color, dismiss, pick) }
                    },
                ),
                caption = stringResource(R.string.title_margins),
            ),
            PrefGroup(
                listOf(
                    switchItem(stringResource(R.string.page_footer_enabled), style.footer.enabled) {
                        setStyle(s.prefs.noteStyle.copy(footer = s.prefs.noteStyle.footer.copy(enabled = it)))
                    },
                    PrefItem(stringResource(R.string.page_footer_left), searchable = false) {
                        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                            ZoneEditor(stringResource(R.string.page_footer_left), style.footer.left) {
                                setStyle(s.prefs.noteStyle.copy(footer = s.prefs.noteStyle.footer.copy(left = it)))
                            }
                        }
                    },
                    PrefItem(stringResource(R.string.page_footer_right), searchable = false) {
                        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                            ZoneEditor(stringResource(R.string.page_footer_right), style.footer.right) {
                                setStyle(s.prefs.noteStyle.copy(footer = s.prefs.noteStyle.footer.copy(right = it)))
                            }
                        }
                    },
                ),
                caption = stringResource(R.string.caption_page_footer),
            ),
            PrefGroup(
                listOf(
                    PrefItem(stringResource(R.string.pref_quick_colours), stringResource(R.string.pref_quick_colours_desc)) {
                        val shown = style.quickColors ?: QuickColorBinding.globalColors(editor)
                        val visible = editor.toolbarColorCount
                        Column(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PrefLabel(stringResource(R.string.pref_quick_colours), stringResource(R.string.pref_quick_colours_desc))
                            QuickColorRow(stringResource(R.string.pref_quick_colours_dark), shown.dark, visible) { i, c ->
                                val cur = s.prefs.noteStyle
                                val base = cur.quickColors ?: QuickColorBinding.globalColors(editor)
                                setStyle(cur.copy(quickColors = base.with(i, c, darkTheme = true)))
                            }
                            QuickColorRow(stringResource(R.string.pref_quick_colours_light), shown.light, visible) { i, c ->
                                val cur = s.prefs.noteStyle
                                val base = cur.quickColors ?: QuickColorBinding.globalColors(editor)
                                setStyle(cur.copy(quickColors = base.with(i, c, darkTheme = false)))
                            }
                            if (style.quickColors != null) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                    PrefTextButton(stringResource(R.string.pref_quick_colours_app)) {
                                        setStyle(s.prefs.noteStyle.copy(quickColors = null))
                                    }
                                }
                            }
                        }
                    },
                ),
                caption = stringResource(R.string.pref_quick_colours),
            ),
        )
    }

    @Composable
    private fun marginSlider(s: PrefsState, edge: PageEdge): PrefItem {
        val style = s.prefs.noteStyle
        val fraction = style.margins.edge(edge) ?: 0.0
        val percent = (fraction * 100.0).toFloat().coerceIn(0f, 100f)
        val title = stringResource(edge.labelRes)
        return sliderItem(title, "${percent.roundToInt()}%", percent, 0f..100f) { v ->
            val next = (v.roundToInt() / 100.0).takeIf { it > 0.0 }
            val cur = s.prefs
            s.update(cur.copy(noteStyle = cur.noteStyle.copy(margins = cur.noteStyle.margins.withEdge(edge, next))))
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun QuickColorRow(label: String, colors: List<Rgba>, visible: Int, onChange: (Int, Rgba) -> Unit) {
        var editing by remember { mutableStateOf<Int?>(null) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrefLabel(label)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                colors.take(visible).forEachIndexed { i, c ->
                    Box {
                        ColorDot(c.toComposeColor(), selected = editing == i) { editing = i }
                        if (editing == i) {
                            PageColorGridPopup(c, onDismiss = { editing = null }) { picked -> onChange(i, picked) }
                        }
                    }
                }
            }
        }
    }

    private fun pageMm(p: Preferences): Pair<Double, Double> {
        val c = p.defaultPageChoice
        return if (c.size == PageSize.CUSTOM) {
            c.customWidthMm to c.customHeightMm
        } else if (c.orientation == Orientation.PORTRAIT) {
            c.size.shortMm to c.size.longMm
        } else {
            c.size.longMm to c.size.shortMm
        }
    }
}
