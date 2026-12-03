package com.softeditor.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix as AColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

// ---------- Loading ----------

fun loadBitmap(ctx: Context, uri: Uri, maxEdge: Int = 3000): Bitmap? {
    val cr = ctx.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2

    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

    val orientation = try {
        cr.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (e: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    val m = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            m.postRotate(90f)
            m.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            m.postRotate(270f)
            m.postScale(-1f, 1f)
        }
        else -> return raw
    }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
}

fun makeThumb(src: Bitmap, edge: Int): Bitmap {
    val scale = edge.toFloat() / max(src.width, src.height)
    if (scale >= 1f) return src
    val w = max(1, (src.width * scale).roundToInt())
    val h = max(1, (src.height * scale).roundToInt())
    return Bitmap.createScaledBitmap(src, w, h, true)
}

// ---------- Geometry (rotate / flip / crop) ----------

fun applyGeometry(src: Bitmap, g: Geometry): Bitmap {
    var bmp = src
    val turns = ((g.turns % 4) + 4) % 4
    if (turns != 0 || g.flipH || g.flipV) {
        val m = Matrix()
        m.postRotate(turns * 90f)
        if (g.flipH) m.postScale(-1f, 1f)
        if (g.flipV) m.postScale(1f, -1f)
        bmp = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }
    val r = g.aspect.ratio
    if (r != null) {
        val w = bmp.width
        val h = bmp.height
        val current = w.toFloat() / h
        var cw = w
        var ch = h
        if (current > r) cw = (h * r).roundToInt() else ch = (w / r).roundToInt()
        cw = cw.coerceIn(1, w)
        ch = ch.coerceIn(1, h)
        if (cw != w || ch != h) {
            bmp = Bitmap.createBitmap(bmp, (w - cw) / 2, (h - ch) / 2, cw, ch)
        }
    }
    return bmp
}

// ---------- Color pipeline ----------

private fun scaleOffset(r: Float, g: Float, b: Float, offset: Float): AColorMatrix {
    return AColorMatrix(
        floatArrayOf(
            r, 0f, 0f, 0f, offset,
            0f, g, 0f, 0f, offset,
            0f, 0f, b, 0f, offset,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

private fun contrastMatrix(c: Float): AColorMatrix = scaleOffset(c, c, c, 128f * (1f - c))

private fun saturationMatrix(s: Float): AColorMatrix {
    val m = AColorMatrix()
    m.setSaturation(s)
    return m
}

fun buildColorMatrix(look: LookParams, a: Adjust): FloatArray {
    val cm = AColorMatrix()
    // Filter
    cm.postConcat(saturationMatrix(look.sat))
    cm.postConcat(scaleOffset(look.r, look.g, look.b, 0f))
    cm.postConcat(contrastMatrix(look.contrast))
    cm.postConcat(scaleOffset(1f, 1f, 1f, 255f * look.bright))
    // Adjustments
    val e = 2f.pow(a.exposure)
    cm.postConcat(scaleOffset(e, e, e, 0f))
    cm.postConcat(scaleOffset(1f, 1f, 1f, 255f * a.brightness * 0.4f))
    cm.postConcat(contrastMatrix(1f + a.contrast * 0.6f))
    cm.postConcat(saturationMatrix((1f + a.saturation).coerceAtLeast(0f)))
    cm.postConcat(scaleOffset(1f + 0.25f * a.warmth, 1f, 1f - 0.25f * a.warmth, 0f))
    cm.postConcat(scaleOffset(1f + 0.08f * a.tint, 1f - 0.2f * a.tint, 1f + 0.08f * a.tint, 0f))
    return cm.array.copyOf()
}

// ---------- Final render (full resolution) ----------

fun renderFinal(
    base: Bitmap,
    colors: FloatArray,
    vignette: Float,
    strokes: List<StrokeData>,
    texts: List<TextItem>
): Bitmap {
    val w = base.width.toFloat()
    val h = base.height.toFloat()
    val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)

    val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    photoPaint.colorFilter = ColorMatrixColorFilter(AColorMatrix(colors))
    c.drawBitmap(base, 0f, 0f, photoPaint)

    if (vignette > 0f) {
        val alpha = (0.75f * vignette * 255f).roundToInt().coerceIn(0, 255)
        val shader = RadialGradient(
            w / 2f, h / 2f, hypot(w, h) / 2f,
            intArrayOf(0x00000000, 0x00000000, alpha shl 24),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        val vp = Paint(Paint.ANTI_ALIAS_FLAG)
        vp.shader = shader
        c.drawRect(0f, 0f, w, h, vp)
    }

    for (s in strokes) {
        val pts = s.points
        if (pts.isEmpty()) continue
        val sp = Paint(Paint.ANTI_ALIAS_FLAG)
        sp.style = Paint.Style.STROKE
        sp.strokeCap = Paint.Cap.ROUND
        sp.strokeJoin = Paint.Join.ROUND
        sp.color = s.color
        sp.strokeWidth = s.width * w
        val path = Path()
        path.moveTo(pts[0].x * w, pts[0].y * h)
        if (pts.size == 1) path.lineTo(pts[0].x * w + 0.1f, pts[0].y * h)
        for (i in 1 until pts.size) path.lineTo(pts[i].x * w, pts[i].y * h)
        c.drawPath(path, sp)
    }

    for (t in texts) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG)
        tp.color = t.color
        tp.textSize = t.size * w
        tp.textAlign = Paint.Align.CENTER
        tp.typeface = if (t.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val fm = tp.fontMetrics
        val baseline = t.y * h - (fm.ascent + fm.descent) / 2f
        c.drawText(t.text, t.x * w, baseline, tp)
    }
    return out
}

// ---------- Saving / sharing ----------

fun saveToGallery(ctx: Context, bmp: Bitmap): Boolean {
    return try {
        val name = "SoftEditor_" + System.currentTimeMillis() + ".jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Soft editor")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        if (Build.VERSION.SDK_INT >= 29) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        true
    } catch (e: Exception) {
        false
    }
}

fun writeShareFile(ctx: Context, bmp: Bitmap): Uri {
    val dir = File(ctx.cacheDir, "shared")
    dir.mkdirs()
    dir.listFiles()?.forEach { it.delete() }
    val f = File(dir, "SoftEditor_" + System.currentTimeMillis() + ".jpg")
    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
    return FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
}
