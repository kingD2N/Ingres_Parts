/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.ingres.parts.PartsPrefs
import org.ingres.parts.UiPhoto
import org.ingres.parts.logic.GlassStyle
import org.ingres.parts.logic.PhotoBlur

// Tampilan Kaca: satu gambar latar di belakang semua halaman, dan kartu yang menampilkan bagian
// latar di belakangnya dalam versi buram. Gambar buram dihitung sekali (seperempat layar) saat foto
// atau tingkat buram berubah; menggulir halaman hanya menggeser gambar itu, tanpa blur per frame.

/** Tampilan Ingres Parts yang sedang dipakai (dimuat dari setelan saat halaman dibuka). */
internal object UiTheme {
    /** true = ikut warna sistem (Material You), false = hijau Ingres. */
    var followSystem by mutableStateOf(true)
    /** Aksen diambil dari foto latar (mengalahkan [followSystem] selama gaya foto dipakai). */
    var accentPhoto by mutableStateOf(false)
    var glass by mutableStateOf(GlassStyle.Config.DEFAULT)
    var hasPhoto by mutableStateOf(false)
    /** Naik setiap foto diganti atau digeser, supaya latar dimuat ulang. */
    var photoVersion by mutableIntStateOf(0)
    /** Warna aksen dari foto; null = foto tanpa warna atau belum dihitung. */
    var photoAccent by mutableStateOf<Int?>(null)

    /** Gaya yang berlaku: gaya foto tanpa foto = Kaca biasa. */
    val style: String
        get() = if (glass.style == GlassStyle.PHOTO && !hasPhoto) GlassStyle.GLASS else glass.style

    val isGlass: Boolean
        get() = style != GlassStyle.CLASSIC

    fun load(context: Context, prefs: PartsPrefs) {
        followSystem = prefs.uiColorSystem
        accentPhoto = prefs.uiAccentPhoto
        glass = prefs.uiGlass
        hasPhoto = UiPhoto.exists(context)
        photoAccent = prefs.uiPhotoAccent.takeIf { it != 0 }
    }
}

/** Gambar latar yang dikecilkan ([px] ARGB) dan seberapa terang fotonya (0..1). */
internal class SmallImage(val key: String, val px: IntArray, val w: Int, val h: Int, val bright: Double)

/** Latar yang sedang tampil: gambar tajam di belakang halaman, gambar buram untuk kartu. */
internal class Backdrop {
    var view by mutableStateOf(IntSize.Zero)
    var sharp by mutableStateOf<ImageBitmap?>(null)
    var blurred by mutableStateOf<Bitmap?>(null)
    var bright by mutableStateOf(0.0)

    /** Posisi gambar berukuran [iw] x [ih] yang menutup layar (tidak gepeng). */
    fun cover(iw: Int, ih: Int): Pair<Offset, Size> {
        val s = maxOf(view.width.toFloat() / iw, view.height.toFloat() / ih)
        val size = Size(iw * s, ih * s)
        return Offset((view.width - size.width) / 2f, (view.height - size.height) / 2f) to size
    }
}

/**
 * Hasil kecil terakhir. Proses aplikasi ini selalu hidup, jadi yang disimpan hanya gambar kecil dan
 * versi buramnya (sekitar 1 MB) supaya halaman langsung tampil saat dibuka lagi; gambar tajam
 * dilepas bersama halamannya. Hanya diubah dari thread utama.
 */
private object BackdropCache {
    var small: SmallImage? = null
    var blurRadius = -1
    var blurred: Bitmap? = null

    fun put(s: SmallImage, radius: Int, b: Bitmap) {
        small = s
        blurRadius = radius
        blurred = b
    }
}

/** Gambar tajam untuk latar; null bila fotonya tidak terbaca. Thread latar. */
private fun loadSharp(context: Context, photo: Boolean, accent: Int, screen: IntSize): Bitmap? =
    // Latar buatan sendiri cukup setengah ukuran layar (isinya lembut).
    if (photo) UiPhoto.load(context) else UiPhoto.aurora(accent, screen.width / 2, screen.height / 2)

/** Kecilkan [sharp] menjadi seperempat layar. Thread latar. */
private fun shrink(sharp: Bitmap, key: String, screen: IntSize): SmallImage {
    val w = maxOf(2, screen.width / SHRINK)
    val h = maxOf(2, screen.height / SHRINK)
    // Dua langkah supaya rincian halus tidak menjadi bintik.
    val half = Bitmap.createScaledBitmap(sharp, w * 2, h * 2, true)
    val tiny = Bitmap.createScaledBitmap(half, w, h, true)
    val px = IntArray(w * h)
    tiny.getPixels(px, 0, w, 0, 0, w, h)
    return SmallImage(key, px, w, h, PhotoBlur.bright(PhotoBlur.glass(px, w, h, 4, 1.0)))
}

private fun blur(s: SmallImage, radius: Int): Bitmap =
    Bitmap.createBitmap(PhotoBlur.glass(s.px, s.w, s.h, radius, s.bright), s.w, s.h, Bitmap.Config.ARGB_8888)

/** Gambar kecil = layar dibagi segini. */
private const val SHRINK = 4

/** Latar halaman sekarang; null = tampilan Klasik. */
internal val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Pembungkus semua halaman: menggambar latar dan menyediakannya untuk kartu kaca. */
@Composable
internal fun GlassHost(prefs: PartsPrefs?, content: @Composable () -> Unit) {
    val on = UiTheme.isGlass
    val backdrop = remember { Backdrop() }
    Box(Modifier.fillMaxSize().onSizeChanged { backdrop.view = it }) {
        if (on) {
            LoadBackdrop(backdrop, prefs)
            BackdropImage(backdrop)
        }
        CompositionLocalProvider(LocalBackdrop provides if (on) backdrop else null) {
            Surface(
                Modifier.fillMaxSize(),
                color = if (on) Color.Transparent else MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                content = content,
            )
        }
    }
}

@Composable
private fun LoadBackdrop(backdrop: Backdrop, prefs: PartsPrefs?) {
    val context = LocalContext.current
    val photo = UiTheme.style == GlassStyle.PHOTO
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val screen = remember { screenSize(context) }
    val key = if (photo) "foto${UiTheme.photoVersion}" else "warna$accent"
    val radius = with(LocalDensity.current) { Math.round(UiTheme.glass.blur.dp.toPx() / SHRINK) }
    var small by remember { mutableStateOf<SmallImage?>(null) }
    remember(key) {
        BackdropCache.small?.takeIf { it.key == key }?.let {
            backdrop.bright = it.bright
            backdrop.blurred = BackdropCache.blurred
        }
    }
    LaunchedEffect(key) {
        val known = BackdropCache.small?.takeIf { it.key == key }
        val sharp = withContext(Dispatchers.Default) { loadSharp(context, photo, accent, screen) }
        if (sharp == null) {
            // Berkas foto rusak atau hilang: kembali ke Kaca tanpa foto.
            UiTheme.hasPhoto = false
            return@LaunchedEffect
        }
        val s = known ?: withContext(Dispatchers.Default) { shrink(sharp, key, screen) }
        val b =
            BackdropCache.blurred?.takeIf { known != null && BackdropCache.blurRadius == radius }
                ?: withContext(Dispatchers.Default) { blur(s, radius) }
        if (photo) {
            val a = withContext(Dispatchers.Default) { PhotoBlur.accent(s.px) }
            UiTheme.photoAccent = a
            if (prefs != null && prefs.uiPhotoAccent != (a ?: 0)) prefs.uiPhotoAccent = a ?: 0
        }
        BackdropCache.put(s, radius, b)
        // Gambar tajam dan buramnya diganti bersamaan.
        backdrop.sharp = sharp.asImageBitmap()
        backdrop.bright = s.bright
        backdrop.blurred = b
        small = s
    }
    LaunchedEffect(small, radius) {
        val s = small ?: return@LaunchedEffect
        if (BackdropCache.small === s && BackdropCache.blurRadius == radius) return@LaunchedEffect
        val b = withContext(Dispatchers.Default) { blur(s, radius) }
        BackdropCache.put(s, radius, b)
        backdrop.blurred = b
    }
}

/** Ukuran layar penuh dalam posisi tegak. */
internal fun screenSize(context: Context): IntSize {
    val b = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
    return IntSize(minOf(b.width(), b.height()), maxOf(b.width(), b.height()))
}

@Composable
private fun BackdropImage(backdrop: Backdrop) {
    val cfg = UiTheme.glass
    Canvas(Modifier.fillMaxSize().background(Color.Black)) {
        // Sebelum gambar tajam selesai dimuat, versi buramnya dipakai dulu supaya tidak berkedip hitam.
        val img = backdrop.sharp ?: backdrop.blurred?.asImageBitmap() ?: return@Canvas
        if (backdrop.view == IntSize.Zero) return@Canvas
        val (at, size) = backdrop.cover(img.width, img.height)
        drawImage(
            img,
            dstOffset = IntOffset(Math.round(at.x), Math.round(at.y)),
            dstSize = IntSize(Math.round(size.width), Math.round(size.height)),
        )
        drawRect(Color.Black.copy(alpha = GlassStyle.effectiveDim(cfg, backdrop.bright) / 100f))
    }
}

/** Kuas satu kartu kaca: gambar buram digeser supaya pas dengan latar di belakang kartu itu. */
internal class GlassBrush(private val backdrop: Backdrop) {
    /** Posisi kartu di layar; berubah saat digulir, kartu digambar ulang dengan geseran baru. */
    var position by mutableStateOf(Offset.Zero)

    private var bitmap: Bitmap? = null
    private var shader: BitmapShader? = null
    private var brush: Brush? = null
    private val matrix = Matrix()

    private fun blurBrush(): Brush? {
        val b = backdrop.blurred ?: return null
        if (backdrop.view == IntSize.Zero) return null
        if (b !== bitmap) {
            val s = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            bitmap = b
            shader = s
            brush = ShaderBrush(s)
        }
        val (at, size) = backdrop.cover(b.width, b.height)
        matrix.setScale(size.width / b.width, size.height / b.height)
        matrix.postTranslate(at.x - position.x, at.y - position.y)
        shader?.setLocalMatrix(matrix)
        return brush
    }

    /** Gambar kartu berbentuk [path] dari [top] sampai [bottom], garis tepi setebal [edge] (piksel). */
    fun draw(scope: DrawScope, path: Path, top: Float, bottom: Float, edge: Float) =
        with(scope) {
            blurBrush()?.let { drawPath(path, it) }
            drawPath(path, Color(GlassStyle.cardOverlay(UiTheme.glass, backdrop.bright)))
            // Tepi terang di atas, memudar ke bawah, seperti cahaya di pinggir kaca.
            drawPath(
                path,
                Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x1FFFFFFF)), startY = top, endY = bottom),
                style = Stroke(edge),
            )
        }
}

@Composable
internal fun rememberGlassBrush(): GlassBrush? {
    val b = LocalBackdrop.current ?: return null
    return remember(b) { GlassBrush(b) }
}

internal fun Modifier.trackGlass(brush: GlassBrush?): Modifier =
    if (brush == null) this else onGloballyPositioned { brush.position = it.positionInRoot() }

/** Kartu kaca berbentuk [shape] di belakang isi; tampilan Klasik = tidak ada apa-apa. */
@Composable
internal fun Modifier.glassPanel(shape: Shape): Modifier {
    val brush = rememberGlassBrush() ?: return this
    return trackGlass(brush).drawBehind {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }
        brush.draw(this, path, 0f, size.height, 1.dp.toPx())
    }
}

/** Blur di belakang jendela sedang diizinkan sistem (mati saat Penghemat baterai). */
internal fun blurEnabled(context: Context): Boolean =
    try {
        context.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled
    } catch (e: Exception) {
        false
    }

/** Panggil di dalam dialog: halaman di belakang dialog ikut diburamkan (tampilan Kaca saja). */
@Composable
internal fun GlassDialogWindow() {
    if (LocalBackdrop.current == null) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val radius = with(LocalDensity.current) { 16.dp.roundToPx() }
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = window.attributes.apply { blurBehindRadius = radius }
        onDispose {}
    }
}

/** Kartu: kaca, atau warna [color] bergaris tepi [border] di tampilan Klasik. */
@Composable
internal fun Modifier.cardPanel(shape: Shape, color: Color, border: Color, width: Dp = 1.dp): Modifier =
    if (LocalBackdrop.current != null) glassPanel(shape).clip(shape)
    else clip(shape).background(color).border(width, border, shape)

/** Daftar panjang (pilih aplikasi) yang barisnya langsung di atas halaman: satu panel kaca. */
@Composable
internal fun Modifier.listPanel(): Modifier {
    if (LocalBackdrop.current == null) return this
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    return padding(horizontal = 12.dp).glassPanel(shape).clip(shape)
}

/** Judul di dalam kartu: putih di atas kaca, warna aksen di tampilan Klasik. */
@Composable
internal fun titleColor(): Color =
    if (LocalBackdrop.current != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary

/** Keterangan di dalam kartu. */
@Composable
internal fun bodyColor(): Color =
    if (LocalBackdrop.current != null) MaterialTheme.colorScheme.onSurfaceVariant
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)

/** Tulisan yang langsung di atas latar (di luar kartu) diberi bayangan supaya jelas di atas foto. */
@Composable
internal fun TextStyle.onBackdrop(): TextStyle =
    if (LocalBackdrop.current != null) copy(shadow = Shadow(Color(0xB3000000), Offset(0f, 1f), 8f)) else this
