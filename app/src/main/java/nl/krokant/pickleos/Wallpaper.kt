package nl.krokant.pickleos

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * De Pickle-achtergrond: augurken, het PICKLE OS-logo en "versie X" eronder.
 * Na elke update maakt Pickle OS hem opnieuw, met het nieuwe versienummer.
 */
object PickleWallpaper {
    // Plek van de tekst in wallpaper_base.png (1080 x 2640)
    private const val TEXT_X = 109f
    private const val TEXT_BASELINE = 1502f
    private const val TEXT_WIDTH = 360f

    fun versionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (e: Exception) { "?" }

    /** Maak de achtergrond precies zo groot als het scherm. */
    fun render(context: Context, width: Int, height: Int): Bitmap {
        val base = BitmapFactory.decodeResource(context.resources, R.drawable.wallpaper_base,
            BitmapFactory.Options().apply { inScaled = false })
        // Tekst op de basis tekenen (in de coördinaten van de basis)
        val src = base.copy(Bitmap.Config.ARGB_8888, true)
        base.recycle()
        val canvas = Canvas(src)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            typeface = ResourcesCompat.getFont(context, R.font.comic_relief)
            textSize = 80f
        }
        val text = "versie " + versionName(context)
        // Even groot als "versie 2.3" op Sils achtergrond; langere nummers worden niet breder dan het logo
        paint.textSize = 80f * TEXT_WIDTH / paint.measureText("versie 2.3")
        val maxWidth = 880f
        if (paint.measureText(text) > maxWidth) paint.textSize *= maxWidth / paint.measureText(text)
        canvas.drawText(text, TEXT_X, TEXT_BASELINE, paint)

        // Vullen en midden uitsnijden (zoals "center crop")
        val scale = max(width.toFloat() / src.width, height.toFloat() / src.height)
        val cw = (width / scale).roundToInt().coerceAtMost(src.width)
        val ch = (height / scale).roundToInt().coerceAtMost(src.height)
        val left = (src.width - cw) / 2
        val top = (src.height - ch) / 2
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, Rect(left, top, left + cw, top + ch), Rect(0, 0, width, height),
            Paint(Paint.FILTER_BITMAP_FLAG))
        src.recycle()
        return out
    }

    /** Zet de achtergrond (start- en vergrendelscherm). Geeft true als het lukte. */
    fun apply(context: Context): Boolean = try {
        val metrics = context.resources.displayMetrics
        val (w, h) = if (Build.VERSION.SDK_INT >= 30) {
            val b = context.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
            b.width() to b.height()
        } else metrics.widthPixels to metrics.heightPixels
        val bmp = render(context, w, h)
        WallpaperManager.getInstance(context).setBitmap(bmp, null, true,
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        bmp.recycle()
        PicklePrefs.setWallpaperVersion(context, versionName(context))
        true
    } catch (e: Exception) { false }

    /** Na een update: staat de achtergrond aan en is de versie nieuw? Dan opnieuw maken. */
    fun refreshIfNeeded(context: Context) {
        if (!PicklePrefs.wallpaperEnabled(context)) return
        if (PicklePrefs.wallpaperVersion(context) == versionName(context)) return
        Thread { apply(context.applicationContext) }.start()
    }
}
