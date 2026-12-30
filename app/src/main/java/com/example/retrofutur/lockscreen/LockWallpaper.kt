package com.example.retrofutur.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.example.retrofutur.R
import com.example.retrofutur.lifequest.DayLogic
import com.example.retrofutur.lifequest.LifeQuestSettings
import com.example.retrofutur.lifequest.LqEvent
import com.example.retrofutur.ui.theme.Laiton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The one call that touches the phone wallpaper, behind an interface so tests can watch it. */
internal fun interface WallpaperSetter {
    /** True when the picture was set on the screens named by [which]. */
    fun set(context: Context, bitmap: Bitmap, which: Int): Boolean
}

internal val SystemWallpaperSetter = WallpaperSetter { context, bitmap, which ->
    val manager = WallpaperManager.getInstance(context)
    manager.isWallpaperSupported && manager.isSetWallpaperAllowed &&
        manager.setBitmap(bitmap, null, false, which) != 0
}

/**
 * Lock screen picture: a brass porthole with the magpie over the roofs, and the next event below.
 * Date and clock are left empty: the phone draws its own there.
 */
object LockWallpaper {
    /** Bump when the drawing changes, so that the picture is set again. */
    private const val DRAWING_VERSION = 2
    private const val PREFS = "lock_wallpaper"
    private const val KEY = "drawn"
    /** Id given by the system to our picture: another id means that something replaced it. */
    private const val ID = "wallpaper_id"

    // Design base of the mock-up (docs/maquettes/v3-laiton.png).
    private const val BASE_WIDTH = 390f
    private const val BASE_HEIGHT = 867f
    /** Height that must stay visible around the centre on short (16:9) screens. */
    private const val MIN_VISIBLE_HEIGHT = 740f

    private const val LEFT = 58f
    private const val TOP = 236f
    private const val WIDTH = 274f
    private const val HEIGHT = 452f
    private const val RADIUS = WIDTH / 2
    private const val CENTER_X = LEFT + RADIUS
    /** Where the near houses merge into one block. */
    private const val GROUND = 668f

    private const val TEXT_BASELINE = 777f
    private const val TEXT_SIZE = 26f
    private const val TEXT_GAP = 14f
    private const val TEXT_MARGIN = 24f

    private const val SUN = 0xFFC95F6D.toInt()
    private const val FAR_ROOFS = 0xFF4A2D5A.toInt()
    private const val FRAME = 0xFF3B2C4F.toInt()

    /** x, width, eaves height. */
    private val FAR = listOf(
        Triple(56, 40, 592), Triple(92, 30, 560), Triple(126, 36, 604), Triple(166, 26, 574),
        Triple(196, 44, 598), Triple(244, 28, 552), Triple(276, 36, 586), Triple(310, 30, 566)
    )
    private val NEAR = listOf(
        Triple(50, 44, 632), Triple(98, 34, 606), Triple(136, 50, 642), Triple(190, 36, 616),
        Triple(230, 42, 640), Triple(276, 30, 600), Triple(308, 40, 628)
    )

    internal var setter: WallpaperSetter = SystemWallpaperSetter

    /** Id of the current lock screen wallpaper (negative when it has none of its own). */
    internal var currentId: (Context) -> Int = ::systemId

    internal fun systemId(context: Context): Int =
        WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_LOCK)

    /** Draws the lock screen picture. [next] null = nothing planned any more. */
    fun render(context: Context, width: Int, height: Int, next: LqEvent?, hideTitle: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Laiton.Ink.toArgb())
        val scale = min(width / BASE_WIDTH, height / MIN_VISIBLE_HEIGHT)
        canvas.translate((width - BASE_WIDTH * scale) / 2, (height - BASE_HEIGHT * scale) / 2)
        canvas.scale(scale, scale)
        drawView(canvas)
        drawFrame(canvas)
        drawMagpie(context, canvas)
        if (next == null) drawNothingPlanned(context, canvas)
        else drawNext(context, canvas, formatTime(next.begin), shownTitle(next, hideTitle))
        return bitmap
    }

    /**
     * Sets the picture on the LOCK screen only, if it is turned on and if what it shows changed, or if
     * another wallpaper (phone settings, theme) took its place. True when it was set.
     */
    @Synchronized
    fun applyIfChanged(context: Context, settings: LifeQuestSettings, events: List<LqEvent>?, nowMillis: Long = System.currentTimeMillis()): Boolean =
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!settings.lockWallpaper) {
                // Forgotten so that turning the option on again draws again.
                if (prefs.contains(KEY)) prefs.edit().remove(KEY).remove(ID).apply()
                false
            } else if (events == null) {
                false
            } else {
                val next = DayLogic.nextEvent(events, nowMillis)
                val (width, height) = screenSize(context)
                val key = listOf(
                    DRAWING_VERSION, width, height, settings.hideLockTitle,
                    next?.let { formatTime(it.begin) }.orEmpty(),
                    next?.let { shownTitle(it, settings.hideLockTitle) }.orEmpty()
                ).joinToString("|")
                val stillThere = prefs.contains(ID) && prefs.getInt(ID, 0) == currentId(context)
                if (stillThere && prefs.getString(KEY, null) == key) {
                    false
                } else {
                    val bitmap = render(context, width, height, next, settings.hideLockTitle)
                    val done = try {
                        setter.set(context, bitmap, WallpaperManager.FLAG_LOCK)
                    } finally {
                        bitmap.recycle()
                    }
                    if (done) prefs.edit().putString(KEY, key).putInt(ID, currentId(context)).apply()
                    done
                }
            }
        } catch (e: Exception) {
            false
        } catch (e: OutOfMemoryError) {
            false
        }

    /** Real size of the screen, held upright. */
    @Suppress("DEPRECATION") // the only way that also works without a window, from a background worker
    private fun screenSize(context: Context): Pair<Int, Int> {
        val metrics = DisplayMetrics()
        context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(metrics)
        return min(metrics.widthPixels, metrics.heightPixels) to max(metrics.widthPixels, metrics.heightPixels)
    }

    private fun formatTime(millis: Long): String = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(millis))

    private fun shownTitle(event: LqEvent, hideTitle: Boolean): String =
        if (hideTitle) "" else event.title.replace(Regex("\\s+"), " ").trim()

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun porthole(grow: Float) = RectF(LEFT - grow, TOP - grow, LEFT + WIDTH + grow, TOP + HEIGHT + grow)

    private fun insidePorthole(x: Float, y: Float, inset: Float): Boolean {
        val straightY = y.coerceIn(TOP + RADIUS, TOP + HEIGHT - RADIUS)
        return hypot(x - CENTER_X, y - straightY) <= RADIUS - inset
    }

    /** Sky, striped sun and roofs, clipped to the porthole. */
    private fun drawView(canvas: Canvas) {
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(porthole(0f), RADIUS, RADIUS, Path.Direction.CW) })

        listOf(230f to 0xFF2C2049, 380f to 0xFF402A5C, 460f to 0xFF613A6B, 530f to 0xFF8A4F72).forEach { (top, color) ->
            canvas.drawRect(50f, top, 340f, GROUND + 40, fill(color.toInt()))
        }

        val sunY = 582f
        val sunRadius = 96f
        val stripe = 2 * sunRadius / 12
        val sun = fill(SUN)
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(CENTER_X, sunY, sunRadius, Path.Direction.CW) })
        for (i in 0 until 12) {
            val top = sunY - sunRadius + i * stripe
            canvas.drawRect(CENTER_X - sunRadius, top, CENTER_X + sunRadius, top + stripe - 1.2f - i * 0.5f, sun)
        }
        canvas.restore()

        drawRoofs(canvas, FAR, fill(FAR_ROOFS))
        val ink = fill(Laiton.Ink.toArgb())
        drawRoofs(canvas, NEAR, ink)
        canvas.drawRect(50f, GROUND, 340f, GROUND + 40, ink)
        drawWindows(canvas)
        canvas.restore()
    }

    private fun drawRoofs(canvas: Canvas, houses: List<Triple<Int, Int, Int>>, paint: Paint) {
        for ((x, k, y) in houses) {
            val left = x.toFloat()
            val eaves = y.toFloat()
            canvas.drawRect(left, eaves, left + k, eaves + 200, paint)
            val roof = Path().apply {
                moveTo(left - 3, eaves + 1)
                lineTo(left + k / 2f, eaves - 20)
                lineTo(left + k + 3, eaves + 1)
                close()
            }
            canvas.drawPath(roof, paint)
            val chimney = left + k * 0.68f
            canvas.drawRect(chimney, eaves - 24, chimney + 6, eaves, paint)
        }
    }

    /** Lit windows of the near houses. Only whole ones: none is cut by the ground or by the frame. */
    private fun drawWindows(canvas: Canvas) {
        val light = fill(Laiton.Brass.toArgb())
        NEAR.forEachIndexed { j, (x, _, y) ->
            for (q in 0 until 6) {
                if ((q * 5 + j * 3) % 4 >= 2) continue
                val left = x + 7f + (q % 2) * 13
                val top = y + 10f + (q / 2) * 14
                val right = left + 5
                val bottom = top + 7
                val whole = bottom <= GROUND - 2 &&
                    insidePorthole(left, bottom, 6f) && insidePorthole(right, bottom, 6f) &&
                    insidePorthole(left, top, 6f) && insidePorthole(right, top, 6f)
                if (whole) canvas.drawRect(left, top, right, bottom, light)
            }
        }
    }

    /** Brass rings and rivets around the porthole. */
    private fun drawFrame(canvas: Canvas) {
        fun ring(grow: Float, color: Int, thickness: Float, alpha: Int = 255) {
            val paint = fill(color).apply {
                style = Paint.Style.STROKE
                strokeWidth = thickness
                this.alpha = alpha
            }
            canvas.drawRoundRect(porthole(grow), RADIUS + grow, RADIUS + grow, paint)
        }
        val brass = Laiton.Brass.toArgb()
        ring(10f, FRAME, 20f)
        ring(20f, brass, 2.4f)
        ring(1f, brass, 2.4f)
        ring(5f, brass, 1f, 128)

        val rivet = fill(brass)
        for (i in 0 until 8) {
            val angle = Math.toRadians(22.5 + 45 * i)
            val straight = (HEIGHT - WIDTH) / 2
            val x = CENTER_X + (RADIUS + 10) * cos(angle).toFloat()
            val y = TOP + HEIGHT / 2 + (if (sin(angle) > 0) straight else -straight) +
                (RADIUS + 10) * sin(angle).toFloat()
            canvas.drawCircle(x, y, 4f, rivet)
        }
    }

    private fun drawMagpie(context: Context, canvas: Canvas) {
        val options = BitmapFactory.Options().apply { inScaled = false }
        val pie = BitmapFactory.decodeResource(context.resources, R.drawable.pie, options) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(pie, null, RectF(62f, 258f, 310f, 526.6f), paint)
        pie.recycle()
    }

    /** Takes the place of the next event when there is none. */
    private fun drawNothingPlanned(context: Context, canvas: Canvas) {
        val paint = fill(Laiton.Muted.toArgb()).apply {
            typeface = ResourcesCompat.getFont(context, R.font.dotgothic16_latin)
            textSize = 20f
            textAlign = Paint.Align.CENTER
            isSubpixelText = true
            isLinearText = true
        }
        canvas.drawText("whatever happens, happens…", BASE_WIDTH / 2, TEXT_BASELINE, paint)
    }

    /** "15:30  Title" centred under the porthole; a long title ends with an ellipsis. */
    private fun drawNext(context: Context, canvas: Canvas, time: String, title: String) {
        val paint = fill(Laiton.Coral.toArgb()).apply {
            typeface = ResourcesCompat.getFont(context, R.font.dotgothic16_latin)
            textSize = TEXT_SIZE
            isSubpixelText = true
            isLinearText = true
        }
        val timeWidth = paint.measureText(time)
        val shown = ellipsize(title, paint, BASE_WIDTH - 2 * TEXT_MARGIN - timeWidth - TEXT_GAP)
        val total = if (shown.isEmpty()) timeWidth else timeWidth + TEXT_GAP + paint.measureText(shown)
        val start = (BASE_WIDTH - total) / 2
        canvas.drawText(time, start, TEXT_BASELINE, paint)
        if (shown.isNotEmpty()) {
            paint.color = Laiton.Cream.toArgb()
            canvas.drawText(shown, start + timeWidth + TEXT_GAP, TEXT_BASELINE, paint)
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0) {
            end--
            // Never cut a surrogate pair (emoji) in two.
            if (end > 0 && text[end - 1].isHighSurrogate()) continue
            val cut = text.substring(0, end).trimEnd() + "…"
            if (paint.measureText(cut) <= maxWidth) return cut
        }
        return ""
    }
}
