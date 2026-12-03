package com.softeditor.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Colors follow the system gray / system color tables of Apple's HIG (Color page).
// Light uses the increased-contrast blue so text and icons reach a 4.5:1 ratio.
class Palette(
    val background: Color,
    val surface: Color,
    val fill: Color,
    val separator: Color,
    val label: Color,
    val secondary: Color,
    val tertiary: Color,
    val accent: Color,
    val accentFill: Color,
    val onAccentFill: Color,
    val destructive: Color
)

val LightPalette = Palette(
    background = Color(242, 242, 247),
    surface = Color(255, 255, 255),
    fill = Color(229, 229, 234),
    separator = Color(209, 209, 214),
    label = Color(0, 0, 0),
    secondary = Color(108, 108, 112),
    tertiary = Color(142, 142, 147),
    accent = Color(30, 110, 244),
    accentFill = Color(30, 110, 244),
    onAccentFill = Color(255, 255, 255),
    destructive = Color(233, 21, 45)
)

val DarkPalette = Palette(
    background = Color(0, 0, 0),
    surface = Color(28, 28, 30),
    fill = Color(44, 44, 46),
    separator = Color(58, 58, 60),
    label = Color(255, 255, 255),
    secondary = Color(174, 174, 178),
    tertiary = Color(142, 142, 147),
    accent = Color(0, 145, 255),
    accentFill = Color(30, 110, 244),
    onAccentFill = Color(255, 255, 255),
    destructive = Color(255, 66, 69)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun SoftTheme(content: @Composable () -> Unit) {
    val palette = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPalette provides palette, content = content)
}

// Text styles: sizes / leading / tracking from the iOS "Large (default)" Dynamic Type table
// and the SF Pro tracking table in Apple's Typography page. Sizes are in sp so they scale
// with the system font-size setting (Android's equivalent of Dynamic Type).
object T {
    val largeTitle = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, letterSpacing = 0.40.sp, fontWeight = FontWeight.Bold)
    val title1 = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = 0.38.sp, fontWeight = FontWeight.Bold)
    val title2 = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.26).sp, fontWeight = FontWeight.Bold)
    val headline = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.43).sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.43).sp, fontWeight = FontWeight.Normal)
    val callout = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.31).sp, fontWeight = FontWeight.Normal)
    val subhead = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.23).sp, fontWeight = FontWeight.Normal)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = (-0.08).sp, fontWeight = FontWeight.Normal)
    val caption1 = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Normal)
}

object S {
    const val appName = "Soft editor"
    const val startSubtitle = "Edit your photos with professional tools."
    const val choosePhoto = "Choose Photo"
    const val close = "Close"
    const val save = "Save"
    const val share = "Share"
    const val compare = "Hold to compare with original"
    const val photo = "Photo being edited"
    const val saved = "Saved to Photos"
    const val saveFailed = "Couldn\u2019t save the photo"
    const val loadFailed = "Couldn\u2019t open this photo"
    const val permissionDenied = "Storage permission is needed to save"
    const val discardTitle = "Discard Edits?"
    const val discardMessage = "Your changes to this photo will be lost."
    const val discard = "Discard"
    const val cancel = "Cancel"
    const val done = "Done"
    const val intensity = "Intensity"
    const val reset = "Reset"
    const val exposure = "Exposure"
    const val brightness = "Brightness"
    const val contrast = "Contrast"
    const val saturation = "Saturation"
    const val warmth = "Warmth"
    const val tint = "Tint"
    const val vignette = "Vignette"
    const val brushSize = "Brush Size"
    const val textSize = "Text Size"
    const val undo = "Undo"
    const val clearAll = "Clear All"
    const val addText = "Add Text"
    const val editText = "Edit Text"
    const val deleteText = "Delete Text"
    const val bold = "Bold"
    const val textDialogTitle = "Text"
    const val defaultText = "Text"
    const val rotateLeft = "Rotate Left"
    const val rotateRight = "Rotate Right"
    const val flipH = "Flip Horizontal"
    const val flipV = "Flip Vertical"
    const val tabFilters = "Filters"
    const val tabAdjust = "Adjust"
    const val tabCrop = "Crop"
    const val tabDraw = "Draw"
    const val tabText = "Text"
    val colorNames = listOf("Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Black", "White")
}
