package com.xnotes.custom.toolcolors

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.xnotes.R
import com.xnotes.ui.PrefItem
import com.xnotes.ui.PrefsState
import com.xnotes.ui.switchItem

/** L'interrupteur de la mémoire de couleur, dans la page Notes des paramètres. */
object ToolColorPreference {

    @Composable
    internal fun item(s: PrefsState): PrefItem {
        val p = s.prefs
        return switchItem(
            stringResource(R.string.pref_tool_color_memory),
            p.toolColorMemory,
            stringResource(R.string.pref_tool_color_memory_desc),
        ) { s.update(p.copy(toolColorMemory = it)) }
    }
}
