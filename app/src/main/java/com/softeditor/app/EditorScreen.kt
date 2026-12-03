package com.softeditor.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as CColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

// ============================================================
// App root
// ============================================================

@Composable
fun SoftEditorApp(vm: EditorViewModel = viewModel()) {
    SoftTheme {
        val p = LocalPalette.current
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        var toast by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        var confirmClose by remember { mutableStateOf(false) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    busy = true
                    val bmp = try {
                        withContext(Dispatchers.IO) { loadBitmap(ctx, uri) }
                    } catch (e: Throwable) {
                        null
                    }
                    busy = false
                    if (bmp != null) vm.loadSource(bmp) else toast = S.loadFailed
                }
            }
        }
        val pickPhoto: () -> Unit = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        val doSave: () -> Unit = {
            scope.launch {
                busy = true
                val ok = try {
                    withContext(Dispatchers.Default) {
                        val bmp = vm.render()
                        if (bmp != null) saveToGallery(ctx, bmp) else false
                    }
                } catch (e: Throwable) {
                    false
                }
                busy = false
                toast = if (ok) S.saved else S.saveFailed
            }
        }

        val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) doSave() else toast = S.permissionDenied
        }

        val onSave: () -> Unit = {
            val needsPermission = Build.VERSION.SDK_INT < 29 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            if (needsPermission) permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else doSave()
        }

        val onShare: () -> Unit = {
            scope.launch {
                busy = true
                val uri = try {
                    withContext(Dispatchers.Default) {
                        vm.render()?.let { writeShareFile(ctx, it) }
                    }
                } catch (e: Throwable) {
                    null
                }
                busy = false
                if (uri != null) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(send, S.share))
                } else {
                    toast = S.saveFailed
                }
            }
        }

        val onClose: () -> Unit = {
            if (vm.hasEdits) confirmClose = true else vm.clear()
        }

        BackHandler(enabled = vm.source != null) { onClose() }

        Box(Modifier.fillMaxSize().background(p.background)) {
            if (vm.source == null) {
                StartScreen(pickPhoto)
            } else {
                EditorScreen(vm, onSave, onShare, onClose)
            }
            if (busy) BusyOverlay()
            toast?.let { message ->
                Box(
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp)
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(p.label)
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Txt(message, T.subhead, p.background)
                    }
                }
                LaunchedEffect(message) {
                    delay(2200)
                    toast = null
                }
            }
            if (confirmClose) {
                ConfirmDialog(
                    title = S.discardTitle,
                    message = S.discardMessage,
                    confirmLabel = S.discard,
                    onConfirm = {
                        confirmClose = false
                        vm.clear()
                    },
                    onCancel = { confirmClose = false }
                )
            }
        }
    }
}

// ============================================================
// Start screen
// ============================================================

@Composable
fun StartScreen(onPick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(96.dp).clip(RoundedCornerShape(22.dp)).background(p.accentFill),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(60.dp)) {
                val lineW = 4.dp.toPx()
                val ys = listOf(0.2f, 0.5f, 0.8f)
                val knobs = listOf(0.36f, 0.64f, 0.3f)
                ys.forEachIndexed { i, fy ->
                    val y = size.height * fy
                    drawRoundRect(
                        Color.White,
                        Offset(0f, y - lineW / 2f),
                        Size(size.width, lineW),
                        CornerRadius(lineW / 2f)
                    )
                    val cx = size.width * knobs[i]
                    drawCircle(p.accentFill, 9.dp.toPx(), Offset(cx, y))
                    drawCircle(Color.White, 7.dp.toPx(), Offset(cx, y))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Txt(S.appName, T.largeTitle, p.label, align = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Txt(S.startSubtitle, T.body, p.secondary, align = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(p.accentFill)
                .tappable(S.choosePhoto, action = onPick),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(p.onAccentFill))
                Spacer(Modifier.width(8.dp))
                Txt(S.choosePhoto, T.headline, p.onAccentFill, maxLines = 1)
            }
        }
    }
}

// ============================================================
// Editor screen
// ============================================================

@Composable
fun EditorScreen(vm: EditorViewModel, onSave: () -> Unit, onShare: () -> Unit, onClose: () -> Unit) {
    val p = LocalPalette.current
    val src = vm.source ?: return
    val geo = vm.geo
    val base by produceState<Bitmap?>(null, src, geo) {
        value = withContext(Dispatchers.Default) { applyGeometry(src, geo) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Top bar
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Icons.Rounded.Close, S.close, action = onClose)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(44.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            vm.comparing = true
                            tryAwaitRelease()
                            vm.comparing = false
                        })
                    }
                    .semantics { contentDescription = S.compare; role = Role.Button },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    Icons.Rounded.Compare, null, Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(if (vm.comparing) p.label else p.accent)
                )
            }
            IconBtn(Icons.Rounded.Share, S.share, action = onShare)
            Spacer(Modifier.width(8.dp))
            PrimaryPill(S.save, action = onSave)
        }

        // Canvas
        Box(Modifier.weight(1f).fillMaxWidth()) {
            base?.let { PhotoCanvas(vm, it) }
        }

        // Tools
        Column(Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(Dp.Hairline).background(p.separator))
            Box(Modifier.fillMaxWidth().height(196.dp)) {
                base?.let { ToolPanel(vm, it) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Tool.values().forEach { t ->
                    TabItem(t.icon(), t.title(), vm.tool == t) { vm.tool = t }
                }
            }
        }
    }
}

private fun Tool.icon(): ImageVector = when (this) {
    Tool.Filters -> Icons.Rounded.AutoAwesome
    Tool.Adjust -> Icons.Rounded.Tune
    Tool.Crop -> Icons.Rounded.Crop
    Tool.Draw -> Icons.Rounded.Brush
    Tool.Text -> Icons.Rounded.TextFields
}

private fun Tool.title(): String = when (this) {
    Tool.Filters -> S.tabFilters
    Tool.Adjust -> S.tabAdjust
    Tool.Crop -> S.tabCrop
    Tool.Draw -> S.tabDraw
    Tool.Text -> S.tabText
}

@Composable
fun RowScope.TabItem(icon: ImageVector, label: String, isSelected: Boolean, action: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier
            .weight(1f)
            .height(58.dp)
            .tappable(label, role = Role.Tab, action = action)
            .semantics { this.selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isSelected) p.accent.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Image(
                icon, null, Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(if (isSelected) p.accent else p.secondary)
            )
        }
        Txt(
            label,
            if (isSelected) T.caption1.copy(fontWeight = FontWeight.SemiBold) else T.caption1,
            if (isSelected) p.accent else p.secondary,
            maxLines = 1
        )
    }
}

// ============================================================
// Photo canvas (preview + overlays)
// ============================================================

@Composable
fun PhotoCanvas(vm: EditorViewModel, base: Bitmap) {
    val p = LocalPalette.current
    val img = remember(base) { base.asImageBitmap() }
    val matrix = vm.colorArray()
    val filter = ColorFilter.colorMatrix(CColorMatrix(matrix))
    val ar = base.width.toFloat() / base.height
    val tm = rememberTextMeasurer()

    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        val boxAr = maxWidth / maxHeight
        val w: Dp = if (ar > boxAr) maxWidth else maxHeight * ar
        val h: Dp = if (ar > boxAr) maxWidth / ar else maxHeight

        val gestures: Modifier = when (vm.tool) {
            Tool.Draw -> Modifier
                .pointerInput(vm.tool) {
                    detectDragGestures(
                        onDragStart = { o -> vm.beginStroke(o.x / size.width, o.y / size.height) },
                        onDrag = { change, _ ->
                            change.consume()
                            vm.extendStroke(change.position.x / size.width, change.position.y / size.height)
                        }
                    )
                }
                .pointerInput(vm.tool) {
                    detectTapGestures { o ->
                        vm.beginStroke(o.x / size.width, o.y / size.height)
                    }
                }
            Tool.Text -> Modifier
                .pointerInput(vm.tool) {
                    detectTapGestures { o ->
                        vm.selectTextAt(
                            o.x / size.width, o.y / size.height,
                            size.width.toFloat(), size.height.toFloat()
                        )
                    }
                }
                .pointerInput(vm.tool) {
                    detectDragGestures(
                        onDragStart = { o ->
                            vm.selectTextAt(
                                o.x / size.width, o.y / size.height,
                                size.width.toFloat(), size.height.toFloat()
                            )
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            vm.moveSelectedText(amount.x / size.width, amount.y / size.height)
                        }
                    )
                }
            else -> Modifier
        }

        Box(Modifier.align(Alignment.Center).size(w, h)) {
            Image(
                bitmap = img,
                contentDescription = S.photo,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                colorFilter = if (vm.comparing) null else filter,
                filterQuality = FilterQuality.High
            )
            Canvas(Modifier.fillMaxSize().then(gestures)) {
                if (vm.comparing) return@Canvas

                val v = vm.adj.vignette
                if (v > 0f) {
                    val radius = hypot(size.width, size.height) / 2f
                    drawRect(
                        brush = Brush.radialGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.75f * v),
                            center = center,
                            radius = radius
                        )
                    )
                }

                vm.strokes.forEach { s ->
                    val pts = s.points
                    if (pts.isNotEmpty()) {
                        val path = Path()
                        path.moveTo(pts[0].x * size.width, pts[0].y * size.height)
                        if (pts.size == 1) path.lineTo(pts[0].x * size.width + 0.1f, pts[0].y * size.height)
                        for (i in 1 until pts.size) {
                            path.lineTo(pts[i].x * size.width, pts[i].y * size.height)
                        }
                        drawPath(
                            path,
                            Color(s.color),
                            style = Stroke(width = s.width * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                vm.texts.forEachIndexed { i, t ->
                    val style = TextStyle(
                        color = Color(t.color),
                        fontSize = (t.size * size.width).toSp(),
                        fontWeight = if (t.bold) FontWeight.Bold else FontWeight.Normal
                    )
                    val layout = tm.measure(t.text, style)
                    val topLeft = Offset(
                        t.x * size.width - layout.size.width / 2f,
                        t.y * size.height - layout.size.height / 2f
                    )
                    drawText(layout, topLeft = topLeft)
                    if (vm.tool == Tool.Text && i == vm.selectedText) {
                        drawRoundRect(
                            p.accent,
                            Offset(topLeft.x - 6.dp.toPx(), topLeft.y - 4.dp.toPx()),
                            Size(layout.size.width + 12.dp.toPx(), layout.size.height + 8.dp.toPx()),
                            CornerRadius(6.dp.toPx()),
                            style = Stroke(2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// Tool panels
// ============================================================

@Composable
fun ToolPanel(vm: EditorViewModel, base: Bitmap) {
    when (vm.tool) {
        Tool.Filters -> FiltersPanel(vm, base)
        Tool.Adjust -> AdjustPanel(vm)
        Tool.Crop -> CropPanel(vm)
        Tool.Draw -> DrawPanel(vm)
        Tool.Text -> TextPanel(vm)
    }
}

@Composable
fun FiltersPanel(vm: EditorViewModel, base: Bitmap) {
    val p = LocalPalette.current
    val thumb by produceState<ImageBitmap?>(null, base) {
        value = withContext(Dispatchers.Default) { makeThumb(base, 160).asImageBitmap() }
    }
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(Looks) { i, look ->
                val sel = vm.filterIndex == i
                val shape = RoundedCornerShape(12.dp)
                val lookFilter = remember(look) {
                    ColorFilter.colorMatrix(CColorMatrix(buildColorMatrix(look.params, Adjust())))
                }
                Column(
                    Modifier
                        .width(72.dp)
                        .tappable(look.name, role = Role.RadioButton) { vm.filterIndex = i }
                        .semantics { this.selected = sel },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(shape)
                            .then(if (sel) Modifier.border(3.dp, p.accent, shape) else Modifier)
                    ) {
                        thumb?.let {
                            Image(
                                it, null, Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                colorFilter = lookFilter
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Txt(
                        look.name,
                        if (sel) T.caption1.copy(fontWeight = FontWeight.SemiBold) else T.caption1,
                        if (sel) p.accent else p.label,
                        maxLines = 1
                    )
                }
            }
        }
        if (vm.filterIndex != 0) {
            Box(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp)) {
                IosSlider(
                    S.intensity, vm.filterIntensity, { vm.filterIntensity = it },
                    range = 0f..1f, bipolar = false, default = 1f
                )
            }
        }
    }
}

@Composable
fun AdjustPanel(vm: EditorViewModel) {
    val a = vm.adj
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IosSlider(S.exposure, a.exposure, { vm.adj = vm.adj.copy(exposure = it) })
        IosSlider(S.brightness, a.brightness, { vm.adj = vm.adj.copy(brightness = it) })
        IosSlider(S.contrast, a.contrast, { vm.adj = vm.adj.copy(contrast = it) })
        IosSlider(S.saturation, a.saturation, { vm.adj = vm.adj.copy(saturation = it) })
        IosSlider(S.warmth, a.warmth, { vm.adj = vm.adj.copy(warmth = it) })
        IosSlider(S.tint, a.tint, { vm.adj = vm.adj.copy(tint = it) })
        IosSlider(S.vignette, a.vignette, { vm.adj = vm.adj.copy(vignette = it) }, range = 0f..1f, bipolar = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextBtn(S.reset) { vm.adj = Adjust() }
        }
    }
}

@Composable
fun CropPanel(vm: EditorViewModel) {
    Column(
        Modifier.fillMaxSize().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(AspectOpt.values().toList()) { _, opt ->
                Chip(opt.label, vm.geo.aspect == opt) { vm.geo = vm.geo.copy(aspect = opt) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ActionBtn(Icons.Rounded.RotateLeft, S.rotateLeft) {
                vm.geo = vm.geo.copy(turns = (vm.geo.turns + 3) % 4)
            }
            ActionBtn(Icons.Rounded.RotateRight, S.rotateRight) {
                vm.geo = vm.geo.copy(turns = (vm.geo.turns + 1) % 4)
            }
            ActionBtn(Icons.Rounded.Flip, S.flipH) {
                vm.geo = vm.geo.copy(flipH = !vm.geo.flipH)
            }
            ActionBtn(Icons.Rounded.Flip, S.flipV, iconRotation = 90f) {
                vm.geo = vm.geo.copy(flipV = !vm.geo.flipV)
            }
        }
    }
}

@Composable
fun SwatchRow(selectedColor: Int, onPick: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Swatches.forEachIndexed { i, c ->
            ColorSwatch(c, S.colorNames[i], selectedColor == c.toArgb()) { onPick(c.toArgb()) }
        }
    }
}

@Composable
fun DrawPanel(vm: EditorViewModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SwatchRow(vm.brushColor) { vm.brushColor = it }
        Box(Modifier.padding(horizontal = 16.dp)) {
            IosSlider(
                S.brushSize, vm.brushSize, { vm.brushSize = it },
                range = 0.004f..0.04f, bipolar = false, default = 0.012f,
                display = { (((it - 0.004f) / 0.036f) * 100f).toInt().toString() }
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.height(44.dp).tappable(S.undo, enabled = vm.strokes.isNotEmpty()) { vm.undoStroke() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                val p = LocalPalette.current
                val c = if (vm.strokes.isNotEmpty()) p.accent else p.tertiary
                Image(Icons.Rounded.Undo, null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(c))
                Spacer(Modifier.width(6.dp))
                Txt(S.undo, T.body, c)
            }
            TextBtn(S.clearAll, color = LocalPalette.current.destructive) { vm.strokes.clear() }
        }
    }
}

@Composable
fun TextPanel(vm: EditorViewModel) {
    val p = LocalPalette.current
    var dialogFor by remember { mutableStateOf<String?>(null) }   // null = closed, "" = new, else edit
    val selected = vm.selectedText in vm.texts.indices

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.height(44.dp).tappable(S.addText) { dialogFor = "" },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(Icons.Rounded.Add, null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(p.accent))
                Spacer(Modifier.width(6.dp))
                Txt(S.addText, T.body, p.accent, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            if (selected) {
                IconBtn(Icons.Rounded.Edit, S.editText) { dialogFor = vm.texts[vm.selectedText].text }
                IconBtn(Icons.Rounded.Delete, S.deleteText, tint = p.destructive) { vm.deleteSelected() }
            }
        }
        SwatchRow(vm.textColor) { c ->
            vm.textColor = c
            vm.updateSelected { it.copy(color = c) }
        }
        Box(Modifier.padding(horizontal = 16.dp)) {
            IosSlider(
                S.textSize, vm.textSize,
                { s ->
                    vm.textSize = s
                    vm.updateSelected { it.copy(size = s) }
                },
                range = 0.03f..0.2f, bipolar = false, default = 0.08f,
                display = { (((it - 0.03f) / 0.17f) * 100f).toInt().toString() }
            )
        }
    }

    dialogFor?.let { initial ->
        TextDialog(
            initial = initial,
            onDone = { text ->
                if (initial.isEmpty()) vm.addText(text) else vm.updateSelected { it.copy(text = text) }
                dialogFor = null
            },
            onCancel = { dialogFor = null }
        )
    }
}

// ============================================================
// Dialogs & overlays
// ============================================================

@Composable
fun TextDialog(initial: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    val p = LocalPalette.current
    var value by remember { mutableStateOf(if (initial.isEmpty()) S.defaultText else initial) }
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(p.surface).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Txt(S.textDialogTitle, T.headline, p.label)
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.fill)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = T.body.copy(color = p.label),
                    cursorBrush = SolidColor(p.accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (value.isNotBlank()) onDone(value.trim())
                    })
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextBtn(S.cancel, color = p.secondary, action = onCancel)
                Spacer(Modifier.width(8.dp))
                PrimaryPill(S.done) { if (value.isNotBlank()) onDone(value.trim()) }
            }
        }
        LaunchedEffect(Unit) {
            runCatching { focus.requestFocus() }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(p.surface).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Txt(title, T.headline, p.label)
            Txt(message, T.subhead, p.secondary)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextBtn(S.cancel, action = onCancel)
                TextBtn(confirmLabel, color = p.destructive, action = onConfirm)
            }
        }
    }
}

@Composable
fun BusyOverlay() {
    val p = LocalPalette.current
    val t = rememberInfiniteTransition(label = "spin")
    val angle by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "angle"
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(80.dp).clip(RoundedCornerShape(18.dp)).background(p.surface),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(32.dp).graphicsLayer { rotationZ = angle }) {
                drawArc(
                    color = p.accent,
                    startAngle = 0f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}
