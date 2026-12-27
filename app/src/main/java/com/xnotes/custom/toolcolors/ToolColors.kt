package com.xnotes.custom.toolcolors

import com.xnotes.canvas.BoxSurface
import com.xnotes.core.model.BoxDefaults
import com.xnotes.core.model.Document
import com.xnotes.core.model.Rgba
import com.xnotes.core.tools.Tool
import com.xnotes.custom.ephemeralpen.EphemeralPen
import com.xnotes.custom.masklayer.MaskLayer
import com.xnotes.ui.Editor
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * Mémoire de couleur : armer un outil remet active la dernière couleur utilisée avec lui dans
 * le document ouvert. Les notes paginées et les PDF seulement ; le canevas infini garde son circuit.
 */
object ToolColors {

    private class Session {
        /** Le dernier outil à couleur armé : une couleur choisie sous la gomme ou la main lui revient. */
        var key: String? = null
        var document = WeakReference<Document>(null)

        /** Vrai pendant que la mémoire pose elle-même une couleur, qui n'est pas un choix à retenir. */
        var applying = false

        /** Changements d'outil en plusieurs temps en cours ; voir [switching]. */
        var held = 0
        var tick = 0
    }

    /** Une session par volet, créée par [configure]. La session ne doit jamais référencer sa clé. */
    private val sessions = WeakHashMap<Editor, Session>()

    /** Le réglage de l'application, commun aux deux volets. */
    @Volatile
    private var enabled = false

    private const val SAVE_DELAY_MS = 600L

    // --- accroches de l'éditeur ---

    /** Les réglages sont chargés ou modifiés, ou le thème vient de changer les pastilles. */
    fun configure(editor: Editor, on: Boolean) {
        val session = sessions.getOrPut(editor) { Session() }
        enabled = on
        if (on) {
            sync(editor, force = true)
        } else {
            session.key = null
            // Sans la mémoire, l'encre est toujours celle d'une pastille.
            if (editor.activeColorIndex < 0) editor.pickColor(0)
        }
        // L'éditeur rebranche ensuite le surlignage du texte sur ses pastilles.
        if (editor.activeColorIndex < 0) editor.view.post { highlightInInk(editor) }
    }

    fun onDocumentShown(editor: Editor) {
        com.xnotes.custom.notestyle.QuickColorBinding.onDocumentShown(editor)
        sync(editor, force = true)
    }

    fun onToolChanged(editor: Editor) = sync(editor, force = false)

    /** Le stylo éphémère ou le stylo calque s'arme ou se désarme, sans que l'outil natif change. */
    fun onPenModeChanged(editor: Editor) = sync(editor, force = false)

    /** Exécute [block], qui change d'outil en plusieurs temps, et ne restaure que la couleur du dernier. */
    fun switching(editor: Editor, block: () -> Unit) {
        val session = sessions[editor] ?: return block()
        session.held++
        try {
            block()
        } finally {
            session.held--
        }
        sync(editor, force = false)
    }

    /** Une pastille a été choisie ou recolorée : l'encre active devient celle de l'outil. */
    fun onColorPicked(editor: Editor) {
        com.xnotes.custom.notestyle.QuickColorBinding.onColorPicked(editor)
        val session = liveSession(editor) ?: return
        if (session.applying) return
        val key = keyOf(editor) ?: session.key ?: return
        remember(editor, session) { it.withInk(key, currentInk(editor)) }
    }

    /** Une couleur de police a été choisie dans la barre de texte ; null la rend automatique. */
    fun onFontColor(editor: Editor, color: Rgba?) {
        val session = liveSession(editor) ?: return
        val inBox = editor.flowText.box != null || editor.controller.tool == Tool.TEXT_BOX
        remember(editor, session) { it.withFont(fontKey(inBox), color) }
    }

    /** Le menu de l'outil Zone de texte va enregistrer [next]. */
    fun onBoxDefaults(editor: Editor, next: BoxDefaults) {
        val session = liveSession(editor) ?: return
        if (next.color == editor.boxDefaults.color) return
        remember(editor, session) { it.withFont(fontKey(inBox = true), next.color) }
    }

    /** Ce avec quoi démarre une nouvelle zone de texte de [document]. */
    fun boxDefaults(document: Document, defaults: BoxDefaults): BoxDefaults {
        val color = fontColor(document, inBox = true) ?: return defaults
        return defaults.copy(color = color)
    }

    /** La couleur de frappe sur une ligne vide de [box], ou de la note si null ; [current] sans mémoire. */
    fun fontColor(document: Document, box: BoxSurface?, current: Rgba?): Rgba? =
        fontColor(document, inBox = box != null) ?: current

    private fun fontColor(document: Document, inBox: Boolean): Rgba? =
        if (enabled) document.toolColors.fonts[fontKey(inBox)] else null

    private fun fontKey(inBox: Boolean): String = if (inBox) Tool.TEXT_BOX.id else Tool.TEXT.id

    // --- mémoire ---

    private fun liveSession(editor: Editor): Session? =
        if (enabled && !editor.canvasOpen) sessions[editor] else null

    private fun keyOf(editor: Editor): String? = ToolColorMemory.keyOf(
        editor.controller.tool,
        ephemeral = EphemeralPen.isArmed(editor),
        mask = MaskLayer.isArmed(editor),
    )

    private fun currentInk(editor: Editor): ToolInk =
        ToolInk(editor.controller.inkColor, editor.activeColorIndex.coerceAtLeast(ToolInk.NO_SWATCH), editor.palette.isDark)

    /** Restaure la couleur de l'outil armé, s'il a changé depuis la dernière fois ou si [force]. */
    private fun sync(editor: Editor, force: Boolean) {
        val session = liveSession(editor) ?: return
        if (session.applying || session.held > 0) return
        val document = editor.state.document
        val key = keyOf(editor) ?: session.key ?: return
        if (!force && key == session.key && session.document.get() === document) return
        session.key = key
        session.document = WeakReference(document)
        val ink = document.toolColors.inks[key]
        if (ink == null) {
            // Première utilisation : l'outil adopte l'encre courante. Rien n'a été choisi, donc rien à enregistrer.
            document.toolColors = document.toolColors.withInk(key, currentInk(editor))
            return
        }
        apply(editor, session, ToolColorMemory.resolve(ink, editor.toolbarColors, editor.toolbarColorCount, editor.palette.isDark))
    }

    private fun apply(editor: Editor, session: Session, ink: ToolInk) {
        session.applying = true
        try {
            if (editor.activeColorIndex != ink.swatch) editor.pickColor(ink.swatch)
            // Une couleur absente des pastilles n'en laisse aucune active : l'encre se pose à la main.
            if (editor.controller.inkColor != ink.color) editor.controller.inkColor = ink.color
        } finally {
            session.applying = false
        }
        if (ink.swatch < 0) highlightInInk(editor)
    }

    private fun highlightInInk(editor: Editor) {
        editor.flowText.highlight = { editor.controller.inkColor }
    }

    private fun remember(editor: Editor, session: Session, change: (ToolColorMemory) -> ToolColorMemory) {
        val document = editor.state.document
        val next = change(document.toolColors)
        if (next == document.toolColors) return
        document.toolColors = next
        // Une couleur seule ne réécrit ni un PDF ni une note hors du dossier : elle part avec leur
        // prochaine modification.
        if (editor.autosaveUri == null || editor.openIsPdf || editor.readOnly) return
        document.dirty = true
        // Un glissement dans le sélecteur passe ici à chaque pas : l'éditeur n'est prévenu qu'à la fin.
        val tick = ++session.tick
        editor.view.postDelayed({
            if (session.tick == tick && editor.state.document === document && document.dirty) editor.refreshContent()
        }, SAVE_DELAY_MS)
    }
}
