package com.softeditor.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

// iOS-style press feedback (dims while pressed) + accessibility semantics.
fun Modifier.tappable(
    label: String? = null,
    role: Role = Role.Button,
    enabled: Boolean = true,
    action: () -> Unit
): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val a by animateFloatAsState(if (pressed) 0.5f else 1f, tween(100), label = "press")
    val current by rememberUpdatedState(action)
    this
        .graphicsLayer { alpha = a }
        .semantics(mergeDescendants = true) {
            this.role = role
            if (label != null) contentDescription = label
            if (enabled) {
                onClick {
                    current()
                    true
                }
            }
        }
        .pointerInput(enabled) {
            if (enabled) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { current() }
                )
            }
        }
}

@Composable
fun Txt(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Unspecified
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color, textAlign = align),
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines
    )
}

// 44 x 44 hit target (Apple HIG: Accessibility > Buttons and controls).
@Composable
fun IconBtn(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    action: () -> Unit
) {
    val p = LocalPalette.current
    Box(
        modifier.size(44.dp).tappable(label, action = action),
        contentAlignment = Alignment.Center
    ) {
        Image(icon, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tint ?: p.accent))
    }
}

// Prominent button: accent applied to the background, label on top (HIG: Color > Liquid Glass color).
@Composable
fun PrimaryPill(label: String, modifier: Modifier = Modifier, action: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier.height(44.dp).tappable(label, action = action),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(p.accentFill)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Txt(label, T.headline, p.onAccentFill, maxLines = 1)
        }
    }
}

@Composable
fun TextBtn(label: String, modifier: Modifier = Modifier, color: Color? = null, action: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier.height(44.dp).tappable(label, action = action),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.padding(horizontal = 12.dp)) {
            Txt(label, T.body, color ?: p.accent, maxLines = 1)
        }
    }
}

@Composable
fun Chip(label: String, selected: Boolean, action: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .height(44.dp)
            .tappable(label, role = Role.RadioButton, action = action)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) p.accentFill else p.fill)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Txt(
                label,
                if (selected) T.subhead.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) else T.subhead,
                if (selected) p.onAccentFill else p.label,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ActionBtn(icon: ImageVector, label: String, iconRotation: Float = 0f, action: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.width(76.dp).height(60.dp).tappable(label, action = action),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            icon, null,
            Modifier.size(24.dp).graphicsLayer { rotationZ = iconRotation },
            colorFilter = ColorFilter.tint(p.accent)
        )
        Spacer(Modifier.height(4.dp))
        Txt(label, T.caption1, p.label, maxLines = 1, align = TextAlign.Center)
    }
}

@Composable
fun ColorSwatch(color: Color, name: String, selected: Boolean, action: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(44.dp)
            .tappable(name, role = Role.RadioButton, action = action)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .then(if (selected) Modifier.border(2.dp, p.label, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(if (selected) 28.dp else 32.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, p.separator, CircleShape)
            )
        }
    }
}

// iOS-style slider: thin track, round white thumb. Double-tap resets to the default value.
@Composable
fun IosSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float> = -1f..1f,
    bipolar: Boolean = true,
    default: Float = 0f,
    display: (Float) -> String = { (it * 100).roundToInt().toString() }
) {
    val p = LocalPalette.current
    val change by rememberUpdatedState(onValueChange)
    var widthPx by remember { mutableStateOf(1f) }
    val thumbR = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }

    fun fromX(x: Float): Float {
        val usable = (widthPx - 2f * thumbR).coerceAtLeast(1f)
        val frac = ((x - thumbR) / usable).coerceIn(0f, 1f)
        var v = range.start + frac * (range.endInclusive - range.start)
        if (bipolar && abs(v) < 0.02f * (range.endInclusive - range.start)) v = 0f
        return v
    }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Txt(label, T.subhead, p.secondary, maxLines = 1)
            Txt(display(value), T.subhead, p.label, maxLines = 1)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .pointerInput(range) {
                    detectTapGestures(
                        onDoubleTap = { change(default) },
                        onTap = { o -> change(fromX(o.x)) }
                    )
                }
                .pointerInput(range) {
                    detectHorizontalDragGestures { c, _ ->
                        c.consume()
                        change(fromX(c.position.x))
                    }
                }
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(value, range)
                    setProgress { v ->
                        change(v.coerceIn(range.start, range.endInclusive))
                        true
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = thumbR
                val cy = size.height / 2f
                val trackH = 4.dp.toPx()
                val x0 = r
                val x1 = size.width - r
                val span = range.endInclusive - range.start
                val frac = ((value - range.start) / span).coerceIn(0f, 1f)
                val tx = x0 + frac * (x1 - x0)
                val zeroFrac = ((0f - range.start) / span).coerceIn(0f, 1f)
                val fillFrom = if (bipolar) x0 + zeroFrac * (x1 - x0) else x0

                drawRoundRect(
                    color = p.separator,
                    topLeft = Offset(x0, cy - trackH / 2f),
                    size = Size(x1 - x0, trackH),
                    cornerRadius = CornerRadius(trackH / 2f)
                )
                val left = minOf(fillFrom, tx)
                val right = maxOf(fillFrom, tx)
                if (right - left > 0.5f) {
                    drawRoundRect(
                        color = p.accent,
                        topLeft = Offset(left, cy - trackH / 2f),
                        size = Size(right - left, trackH),
                        cornerRadius = CornerRadius(trackH / 2f)
                    )
                }
                drawCircle(Color.Black.copy(alpha = 0.25f), r + 1.dp.toPx(), Offset(tx, cy + 1.dp.toPx()))
                drawCircle(Color.White, r, Offset(tx, cy))
                drawCircle(p.tertiary, r, Offset(tx, cy), style = Stroke(1.dp.toPx()))
            }
        }
    }
}
