package com.xnotes.custom.scratchpad

import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import com.xnotes.canvas.InteractionController
import com.xnotes.core.geometry.Pt
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.Stroke
import com.xnotes.core.stroke.Sample
import com.xnotes.core.stroke.Stabilizer
import com.xnotes.core.stroke.StrokeSimplify
import com.xnotes.core.tools.Tool
import com.xnotes.custom.ephemeralpen.InMemoryInk
import com.xnotes.platform.AndroidRasterSurface
import com.xnotes.platform.AndroidRenderer

/**
 * Surface d'écriture de l'ardoise : les traits terminés vont dans un bitmap, le trait
 * en cours est redessiné chaque image. Un changement de document ferme la session.
 */
class ScratchpadView(context: Context) : View(context) {

    private var session: ScratchpadSession? = null
    private var documentOf: () -> Any? = { null }
    private var fingerDraws: () -> Boolean = { false }

    private val eraser = ScratchpadEraser()

    private var settled: AndroidRasterSurface? = null
    private var paintedEpoch = -1
    private var paintedRev = -1
    private var inkRev = 0

    private var drawingPointerId = -1
    private var drawingIsStylus = false
    private var erasing = false
    private var strokeStartTimeMs = 0L
    private var steadier: Stabilizer? = null

    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        val session = session
        if (session != null && session.isOpen && session.document !== documentOf()) {
            session.close()
        } else {
            eraser.tick()
        }
        true
    }

    init {
        setWillNotDraw(false)
    }

    fun bind(
        session: ScratchpadSession,
        documentOf: () -> Any?,
        fingerDraws: () -> Boolean,
        input: ScratchpadEraser.Input,
    ) {
        this.session = session
        this.documentOf = documentOf
        this.fingerDraws = fingerDraws
        eraser.session = session
        eraser.input = input
        eraser.onInkChanged = {
            inkRev++
            ensureSettled()
            postInvalidateOnAnimation()
        }
        postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(preDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDraw)
        dropSettled()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        ensureSettled()
    }

    override fun onDraw(canvas: Canvas) {
        val session = session ?: return
        if (!session.isOpen) return
        ensureSettled()
        val paper = session.style?.paper ?: return
        canvas.drawColor(paper.toArgb())
        val bmp = settled?.bitmap
        if (bmp != null && !bmp.isRecycled) canvas.drawBitmap(bmp, 0f, 0f, null)
        session.live?.let { InMemoryInk.paint(AndroidRenderer(canvas), it) }
        eraser.paintCursor(AndroidRenderer(canvas))
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (session?.isOpen != true) return false
        eraser.onGenericMotion(event)
        postInvalidateOnAnimation()
        return true
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (session?.isOpen != true) return false
        eraser.onHover(event)
        postInvalidateOnAnimation()
        return true
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val session = session ?: return false
        if (!session.isOpen) return false
        parent?.requestDisallowInterceptTouchEvent(true)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> startPointer(event, 0)
            MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                val action = eraser.actionFor(event, i, fingerDraws())
                if (action == ScratchpadEraser.Action.IGNORE) return true
                if (drawingPointerId >= 0 && drawingIsStylus && !erasing) return true
                startPointer(event, i)
            }
            MotionEvent.ACTION_MOVE -> {
                if (drawingPointerId < 0) return true
                val idx = event.findPointerIndex(drawingPointerId)
                if (idx < 0) return true
                if (erasing) {
                    for (h in 0 until event.historySize) {
                        eraser.moveContact(
                            event.getHistoricalX(idx, h).toDouble(),
                            event.getHistoricalY(idx, h).toDouble(),
                        )
                    }
                    eraser.moveContact(event.getX(idx).toDouble(), event.getY(idx).toDouble())
                    postInvalidateOnAnimation()
                } else {
                    for (h in 0 until event.historySize) {
                        addStrokePoint(
                            event.getHistoricalX(idx, h).toDouble(),
                            event.getHistoricalY(idx, h).toDouble(),
                            if (drawingIsStylus) event.getHistoricalPressure(idx, h).toDouble() else 1.0,
                            event.getHistoricalEventTime(h),
                            force = false,
                        )
                    }
                    addStrokePoint(
                        event.getX(idx).toDouble(), event.getY(idx).toDouble(),
                        pressureOf(event, idx, drawingIsStylus), event.eventTime, force = false,
                    )
                    postInvalidateOnAnimation()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == drawingPointerId) endPointer(event)
            }
            MotionEvent.ACTION_UP -> if (drawingPointerId >= 0) endPointer(event)
            MotionEvent.ACTION_CANCEL -> abandon()
        }
        return true
    }

    private fun startPointer(event: MotionEvent, index: Int) {
        when (eraser.actionFor(event, index, fingerDraws())) {
            ScratchpadEraser.Action.DRAW -> {
                val stylus = isStylus(event, index)
                beginDraw(
                    event.getX(index).toDouble(), event.getY(index).toDouble(),
                    pressureOf(event, index, stylus), event.eventTime,
                    event.getPointerId(index), stylus,
                )
            }
            ScratchpadEraser.Action.ERASE -> beginErase(
                event.getX(index).toDouble(), event.getY(index).toDouble(),
                event.getPointerId(index),
            )
            ScratchpadEraser.Action.IGNORE -> Unit
        }
    }

    private fun beginErase(x: Double, y: Double, pointerId: Int) {
        abandon()
        erasing = true
        drawingPointerId = pointerId
        drawingIsStylus = true
        eraser.beginContact(x, y)
        postInvalidateOnAnimation()
    }

    private fun beginDraw(x: Double, y: Double, pressure: Double, timeMs: Long, pointerId: Int, stylus: Boolean) {
        val session = session ?: return
        val style = session.style ?: return
        abandon()
        val cfg = style.config
        val stroke = Stroke(Tool.PEN, cfg, speedScale = style.speedScale, smoothScale = 1.0)
        stroke.finished = false
        stroke.addSample(Sample(x, y, pressure.coerceIn(0.0, 1.0)))
        steadier = Stabilizer.forStroke(cfg.stabilize, cfg.stabilizeTrail, cfg.stabilizeCrossover, style.speedScale)
        steadier?.start(x, y, 0.0)
        session.live = stroke
        drawingPointerId = pointerId
        drawingIsStylus = stylus
        strokeStartTimeMs = timeMs
        setUnbufferedStylus(stylus)
        postInvalidateOnAnimation()
    }

    private fun addStrokePoint(vx: Double, vy: Double, pressure: Double, timeMs: Long, force: Boolean) {
        val stroke = session?.live ?: return
        var t = (timeMs - strokeStartTimeMs).toDouble()
        val nib = Pt(vx, vy)
        val steady = steadier
        val at = when {
            steady == null -> nib
            force -> {
                if (steady.moved) t = steady.tipTime
                nib
            }
            else -> {
                steady.step(nib.x, nib.y, t)
                Pt(steady.x, steady.y)
            }
        }
        val last = stroke.samples.lastOrNull()
        val gate = InteractionController.MIN_SAMPLE_DIST
        if (force || last == null || Pt(last.x, last.y).manhattanTo(at) >= gate) {
            stroke.addSample(Sample(at.x, at.y, pressure.coerceIn(0.0, 1.0), t))
        }
        if (steady != null && !force) {
            stroke.setTip(Sample(nib.x, nib.y, pressure.coerceIn(0.0, 1.0), steady.tipTime))
        }
    }

    private fun endPointer(e: MotionEvent) {
        if (erasing) {
            val idx = e.findPointerIndex(drawingPointerId).coerceAtLeast(0)
            eraser.moveContact(e.getX(idx).toDouble(), e.getY(idx).toDouble())
            eraser.endContact()
            drawingPointerId = -1
            drawingIsStylus = false
            erasing = false
            postInvalidateOnAnimation()
            return
        }
        val idx = e.findPointerIndex(drawingPointerId).coerceAtLeast(0)
        addStrokePoint(
            e.getX(idx).toDouble(), e.getY(idx).toDouble(),
            pressureOf(e, idx, drawingIsStylus), e.eventTime, force = true,
        )
        val session = session ?: return
        val stroke = session.live
        drawingPointerId = -1
        steadier = null
        setUnbufferedStylus(false)
        session.live = null
        if (stroke != null && !stroke.isEmpty) {
            stroke.finished = true
            simplifyForCommit(stroke)
            session.ink.add(stroke)
            settled?.takeIf { it.bitmap.isRecycled.not() }?.let { InMemoryInk.paint(it.renderer(), stroke) }
        }
        postInvalidateOnAnimation()
    }

    private fun abandon() {
        session?.live = null
        drawingPointerId = -1
        drawingIsStylus = false
        erasing = false
        steadier = null
        eraser.cancel()
        setUnbufferedStylus(false)
        postInvalidateOnAnimation()
    }

    private fun simplifyForCommit(stroke: Stroke) {
        stroke.freezeSpeedWidths()
        if (StrokeSimplify.enabled && !stroke.straight) {
            val slim = StrokeSimplify.simplify(
                stroke.samples, stroke.geometry().halfWidths, InteractionController.SIMPLIFY_EPS,
                stroke.smoothScale, stroke.config.directionStrength,
            )
            if (slim.size != stroke.sampleCount) {
                stroke.setSamples(slim)
                stroke.invalidate()
                return
            }
        }
        stroke.trimToSize()
    }

    private fun ensureSettled() {
        val session = session ?: return
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return
        val cur = settled
        val epochChanged = paintedEpoch != session.epoch
        if (!epochChanged &&
            paintedRev == inkRev &&
            cur != null && !cur.bitmap.isRecycled &&
            cur.width >= w && cur.height >= h
        ) return
        val keepW = if (epochChanged) 0 else (cur?.width ?: 0)
        val keepH = if (epochChanged) 0 else (cur?.height ?: 0)
        val nw = stepUp(maxOf(w, keepW))
        val nh = stepUp(maxOf(h, keepH))
        dropSettled()
        val surface = AndroidRasterSurface.create(nw, nh)
        surface.fill(Rgba(0, 0, 0, 0))
        val r = surface.renderer()
        for (held in session.ink.strokes) InMemoryInk.paint(r, held.stroke)
        settled = surface
        paintedEpoch = session.epoch
        paintedRev = inkRev
    }

    private fun dropSettled() {
        settled?.recycle()
        settled = null
        paintedEpoch = -1
        paintedRev = -1
    }

    private fun setUnbufferedStylus(on: Boolean) {
        if (Build.VERSION.SDK_INT < 30) return
        requestUnbufferedDispatch(if (on) InputDevice.SOURCE_STYLUS else InputDevice.SOURCE_CLASS_NONE)
    }

    private fun isStylus(e: MotionEvent, index: Int): Boolean {
        val t = e.getToolType(index)
        return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER
    }

    private fun pressureOf(e: MotionEvent, index: Int, stylus: Boolean): Double =
        if (stylus) e.getPressure(index).toDouble() else 1.0

    companion object {
        private const val BITMAP_STEP = 128
        private fun stepUp(px: Int): Int = ((px + BITMAP_STEP - 1) / BITMAP_STEP).coerceAtLeast(1) * BITMAP_STEP
    }
}
