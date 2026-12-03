package com.softeditor.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import kotlin.math.max

enum class Tool { Filters, Adjust, Crop, Draw, Text }

enum class AspectOpt(val label: String, val ratio: Float?) {
    Original("Original", null),
    Square("1:1", 1f),
    R43("4:3", 4f / 3f),
    R34("3:4", 3f / 4f),
    R169("16:9", 16f / 9f),
    R916("9:16", 9f / 16f)
}

data class Geometry(
    val turns: Int = 0,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val aspect: AspectOpt = AspectOpt.Original
)

data class Adjust(
    val exposure: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val vignette: Float = 0f
)

data class LookParams(
    val sat: Float = 1f,
    val contrast: Float = 1f,
    val bright: Float = 0f,
    val r: Float = 1f,
    val g: Float = 1f,
    val b: Float = 1f
)

class Look(val name: String, val params: LookParams)

val Looks = listOf(
    Look("Original", LookParams()),
    Look("Vivid", LookParams(sat = 1.4f, contrast = 1.1f)),
    Look("Warm", LookParams(sat = 1.1f, r = 1.08f, b = 0.9f)),
    Look("Cool", LookParams(sat = 1.05f, r = 0.92f, b = 1.1f)),
    Look("Fade", LookParams(sat = 0.8f, contrast = 0.85f, bright = 0.08f)),
    Look("Chrome", LookParams(sat = 1.25f, contrast = 1.2f)),
    Look("Instant", LookParams(sat = 1.1f, contrast = 0.95f, bright = 0.05f, r = 1.06f, b = 0.92f)),
    Look("Dramatic", LookParams(sat = 0.85f, contrast = 1.4f, bright = -0.05f)),
    Look("Mono", LookParams(sat = 0f)),
    Look("Silver", LookParams(sat = 0f, contrast = 1.1f, bright = 0.06f)),
    Look("Noir", LookParams(sat = 0f, contrast = 1.4f, bright = -0.06f)),
    Look("Sepia", LookParams(sat = 0f, r = 1.1f, g = 0.9f, b = 0.65f))
)

// Colors for the brush / text (iOS system colors, default light values from Apple's color table).
val Swatches = listOf(
    Color(255, 56, 60), Color(255, 141, 40), Color(255, 204, 0), Color(52, 199, 89),
    Color(0, 136, 255), Color(203, 48, 224), Color(0, 0, 0), Color(255, 255, 255)
)

// Overlay coordinates are normalized (0..1) relative to the final image; sizes relative to its width.
class StrokeData(val color: Int, val width: Float) {
    val points = mutableStateListOf<Offset>()
}

data class TextItem(
    val text: String,
    val x: Float,
    val y: Float,
    val color: Int,
    val size: Float,
    val bold: Boolean
)

class EditorViewModel : ViewModel() {
    var source by mutableStateOf<Bitmap?>(null)
        private set
    var tool by mutableStateOf(Tool.Filters)
    var filterIndex by mutableIntStateOf(0)
    var filterIntensity by mutableFloatStateOf(1f)
    var adj by mutableStateOf(Adjust())
    var geo by mutableStateOf(Geometry())
    var comparing by mutableStateOf(false)

    var brushColor by mutableIntStateOf(Swatches[0].toArgb())
    var brushSize by mutableFloatStateOf(0.012f)
    val strokes = mutableStateListOf<StrokeData>()

    var textColor by mutableIntStateOf(Swatches[7].toArgb())
    var textSize by mutableFloatStateOf(0.08f)
    val texts = mutableStateListOf<TextItem>()
    var selectedText by mutableIntStateOf(-1)

    val hasEdits: Boolean
        get() = filterIndex != 0 || adj != Adjust() || geo != Geometry() ||
            strokes.isNotEmpty() || texts.isNotEmpty()

    fun loadSource(b: Bitmap) {
        resetAll()
        tool = Tool.Filters
        source = b
    }

    fun clear() {
        resetAll()
        source = null
    }

    fun resetAll() {
        filterIndex = 0
        filterIntensity = 1f
        adj = Adjust()
        geo = Geometry()
        strokes.clear()
        texts.clear()
        selectedText = -1
        comparing = false
    }

    fun colorArray(): FloatArray {
        val look = Looks[filterIndex].params
        val t = filterIntensity
        val mixed = LookParams(
            sat = lerpF(1f, look.sat, t),
            contrast = lerpF(1f, look.contrast, t),
            bright = lerpF(0f, look.bright, t),
            r = lerpF(1f, look.r, t),
            g = lerpF(1f, look.g, t),
            b = lerpF(1f, look.b, t)
        )
        return buildColorMatrix(mixed, adj)
    }

    // Drawing
    fun beginStroke(x: Float, y: Float) {
        val s = StrokeData(brushColor, brushSize)
        s.points.add(Offset(x, y))
        strokes.add(s)
    }

    fun extendStroke(x: Float, y: Float) {
        strokes.lastOrNull()?.points?.add(Offset(x, y))
    }

    fun undoStroke() {
        if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
    }

    // Text
    fun addText(text: String) {
        texts.add(TextItem(text, 0.5f, 0.5f, textColor, textSize, true))
        selectedText = texts.lastIndex
    }

    fun updateSelected(transform: (TextItem) -> TextItem) {
        val i = selectedText
        if (i in texts.indices) texts[i] = transform(texts[i])
    }

    fun deleteSelected() {
        val i = selectedText
        if (i in texts.indices) texts.removeAt(i)
        selectedText = -1
    }

    fun selectTextAt(nx: Float, ny: Float, w: Float, h: Float) {
        var best = -1
        var bestDist = Float.MAX_VALUE
        texts.forEachIndexed { i, t ->
            val dx = (t.x - nx) * w
            val dy = (t.y - ny) * h
            val dist = kotlin.math.hypot(dx, dy)
            val radius = max(t.size * w * max(2, t.text.length) * 0.35f, 80f)
            if (dist < radius && dist < bestDist) {
                best = i
                bestDist = dist
            }
        }
        selectedText = best
        if (best >= 0) {
            textColor = texts[best].color
            textSize = texts[best].size
        }
    }

    fun moveSelectedText(dxNorm: Float, dyNorm: Float) {
        updateSelected {
            it.copy(
                x = (it.x + dxNorm).coerceIn(0f, 1f),
                y = (it.y + dyNorm).coerceIn(0f, 1f)
            )
        }
    }

    fun render(): Bitmap? {
        val s = source ?: return null
        val base = applyGeometry(s, geo)
        return renderFinal(base, colorArray(), adj.vignette, strokes.toList(), texts.toList())
    }
}

fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
