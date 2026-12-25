/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.UiPhoto
import org.ingres.parts.logic.GlassStyle
import org.ingres.parts.logic.PhotoCrop

/** Gaya yang sedang dipakai, untuk baris di halaman Layar & sentuhan. */
@Composable
internal fun lookSummary(): String =
    stringResource(
        when (UiTheme.style) {
            GlassStyle.GLASS -> R.string.look_glass
            GlassStyle.PHOTO -> R.string.look_photo
            else -> R.string.look_classic
        },
    )

/** Foto yang sedang diatur posisinya. */
private class Editing(val image: ImageBitmap, val start: PhotoCrop)

/** Tampilan Ingres Parts: gaya, foto latar, slider kaca, warna aksen, dan panel Game Toolbox. */
@Composable
internal fun AppearanceScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var toolboxGlass by remember { mutableStateOf(prefs.toolboxGlass) }
    var status by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    val cfg = UiTheme.glass

    fun save(c: GlassStyle.Config) {
        UiTheme.glass = c
        prefs.uiGlass = c
    }

    // Buka pengatur posisi untuk foto yang sudah disalin; [start] = posisi awal.
    suspend fun edit(start: PhotoCrop) {
        val src = withContext(Dispatchers.IO) { UiPhoto.loadSource(context) }
        status = if (src == null) R.string.look_failed else null
        if (src != null) editing = Editing(src.asImageBitmap(), start)
    }

    fun picked(uri: Uri?) {
        if (uri == null) return
        status = R.string.look_loading
        scope.launch {
            val ok = withContext(Dispatchers.IO) { UiPhoto.importFrom(context, uri) }
            if (ok) edit(PhotoCrop.DEFAULT) else status = R.string.look_failed
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked(it) }
    // Cadangan untuk ROM tanpa pemilih foto: pemilih berkas biasa.
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked(it) }

    fun pick() {
        try {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            files.launch(arrayOf("image/*"))
        }
    }

    val now = editing
    if (now != null) {
        PhotoEditor(
            now.image,
            now.start,
            onCancel = { editing = null },
            onDone = { crop ->
                editing = null
                status = R.string.look_loading
                scope.launch {
                    val s = screenSize(context)
                    val ok = withContext(Dispatchers.IO) { UiPhoto.render(context, crop, s.width, s.height) }
                    status = if (ok) null else R.string.look_failed
                    if (ok) {
                        prefs.uiPhotoCrop = crop
                        UiTheme.photoVersion++
                        UiTheme.hasPhoto = true
                        save(UiTheme.glass.withStyle(GlassStyle.PHOTO))
                    }
                }
            },
        )
        return
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.look_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.look_style)) {
                    RadioRow(stringResource(R.string.look_classic), stringResource(R.string.look_classic_desc), !UiTheme.isGlass) {
                        save(cfg.withStyle(GlassStyle.CLASSIC))
                    }
                    RadioRow(
                        stringResource(R.string.look_glass),
                        stringResource(R.string.look_glass_desc),
                        UiTheme.style == GlassStyle.GLASS,
                    ) {
                        save(cfg.withStyle(GlassStyle.GLASS))
                    }
                    RadioRow(
                        stringResource(R.string.look_photo),
                        stringResource(R.string.look_photo_desc),
                        UiTheme.style == GlassStyle.PHOTO,
                    ) {
                        // Belum ada foto: langsung minta pilih; gaya berubah setelah fotonya dipakai.
                        if (UiTheme.hasPhoto) save(cfg.withStyle(GlassStyle.PHOTO)) else pick()
                    }
                    status?.let {
                        Text(
                            stringResource(it),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (it == R.string.look_failed) MaterialTheme.colorScheme.error else bodyColor(),
                            modifier = Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            if (UiTheme.style == GlassStyle.PHOTO) {
                item {
                    Section(stringResource(R.string.look_photo_section)) {
                        ClickRow(stringResource(R.string.look_pick), stringResource(R.string.look_pick_desc)) { pick() }
                        if (remember(UiTheme.photoVersion) { UiPhoto.hasSource(context) }) {
                            ClickRow(stringResource(R.string.look_adjust), stringResource(R.string.look_adjust_desc)) {
                                scope.launch { edit(prefs.uiPhotoCrop) }
                            }
                        }
                        ClickRow(stringResource(R.string.look_remove), stringResource(R.string.look_remove_desc)) {
                            UiPhoto.delete(context)
                            UiTheme.hasPhoto = false
                            save(cfg.withStyle(GlassStyle.GLASS))
                        }
                    }
                }
            }
            if (UiTheme.isGlass) {
                item { GlassSliders(cfg, { UiTheme.glass = it }, { save(UiTheme.glass) }) }
            }
            item {
                Section(stringResource(R.string.look_accent)) {
                    val fromPhoto = UiTheme.accentPhoto && UiTheme.style == GlassStyle.PHOTO

                    fun accent(photo: Boolean, system: Boolean) {
                        UiTheme.accentPhoto = photo
                        prefs.uiAccentPhoto = photo
                        if (photo) return
                        UiTheme.followSystem = system
                        prefs.uiColorSystem = system
                    }
                    RadioRow(
                        stringResource(R.string.mc_app_system),
                        stringResource(R.string.look_accent_system_desc),
                        !fromPhoto && UiTheme.followSystem,
                    ) {
                        accent(photo = false, system = true)
                    }
                    RadioRow(
                        stringResource(R.string.mc_app_green),
                        stringResource(R.string.mc_app_green_desc),
                        !fromPhoto && !UiTheme.followSystem,
                    ) {
                        accent(photo = false, system = false)
                    }
                    if (UiTheme.style == GlassStyle.PHOTO) {
                        RadioRow(
                            stringResource(R.string.look_accent_photo),
                            stringResource(
                                if (UiTheme.photoAccent != null) R.string.look_accent_photo_desc else R.string.look_accent_photo_none,
                            ),
                            fromPhoto,
                        ) {
                            accent(photo = true, system = UiTheme.followSystem)
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.toolbox_title)) {
                    val blurOff = remember { !blurEnabled(context) }
                    SwitchRow(
                        stringResource(R.string.look_toolbox),
                        stringResource(if (toolboxGlass && blurOff) R.string.look_toolbox_no_blur else R.string.look_toolbox_desc),
                        toolboxGlass,
                    ) {
                        toolboxGlass = it
                        prefs.toolboxGlass = it
                    }
                }
            }
        }
    }
}

/** Slider kaca: latar ikut berubah selama digeser, disimpan saat dilepas. */
@Composable
private fun GlassSliders(cfg: GlassStyle.Config, onChange: (GlassStyle.Config) -> Unit, onDone: () -> Unit) {
    val bright = LocalBackdrop.current?.bright ?: 0.0
    val minDim = GlassStyle.minDim(bright)
    val dim = GlassStyle.effectiveDim(cfg, bright)
    Section(stringResource(R.string.look_glass_section)) {
        GlassSlider(stringResource(R.string.look_blur, cfg.blur), null, cfg.blur, GlassStyle.BLUR_MIN, GlassStyle.BLUR_MAX, onDone) {
            onChange(cfg.withBlur(it))
        }
        GlassSlider(
            stringResource(R.string.look_dim, dim),
            if (minDim > 0) stringResource(R.string.look_dim_min, minDim) else null,
            dim, minDim, GlassStyle.DIM_MAX, onDone,
        ) {
            onChange(cfg.withDim(it))
        }
        GlassSlider(stringResource(R.string.look_card, cfg.card), null, cfg.card, GlassStyle.CARD_MIN, GlassStyle.CARD_MAX, onDone) {
            onChange(cfg.withCard(it))
        }
        ClickRow(stringResource(R.string.look_reset), stringResource(R.string.look_reset_desc)) {
            onChange(cfg.reset())
            onDone()
        }
    }
}

@Composable
private fun GlassSlider(title: String, note: String?, value: Int, min: Int, max: Int, onDone: () -> Unit, onChange: (Int) -> Unit) {
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor())
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = bodyColor())
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(Math.round(it).coerceIn(min, max)) },
            onValueChangeFinished = onDone,
            valueRange = min.toFloat()..max.toFloat(),
        )
    }
}

/** Atur posisi foto di layar penuh: satu jari menggeser, dua jari memperbesar. */
@Composable
private fun PhotoEditor(image: ImageBitmap, start: PhotoCrop, onCancel: () -> Unit, onDone: (PhotoCrop) -> Unit) {
    var crop by remember(image) { mutableStateOf(start) }
    BackHandler { onCancel() }
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(image) {
            detectTransformGestures { centroid, pan, zoom, _ ->
                crop = crop.gesture(pan.x, pan.y, zoom, centroid.x, centroid.y, image.width, image.height, size.width, size.height)
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = crop.rect(image.width, image.height, size.width.toInt(), size.height.toInt())
            drawImage(
                image,
                srcOffset = IntOffset(Math.round(r[0]), Math.round(r[1])),
                srcSize = IntSize(maxOf(1, Math.round(r[2] - r[0])), maxOf(1, Math.round(r[3] - r[1]))),
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(16.dp)
                .fillMaxWidth()
                .background(Color(0xCC101513), RoundedCornerShape(24.dp))
                .padding(16.dp),
        ) {
            Text(
                stringResource(R.string.look_edit_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.look_edit_cancel), color = Color.White) }
                Button(onClick = { onDone(crop) }) { Text(stringResource(R.string.look_edit_use)) }
            }
        }
    }
}
