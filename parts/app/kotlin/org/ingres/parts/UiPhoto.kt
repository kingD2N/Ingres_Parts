/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import org.ingres.parts.logic.PhotoCrop

/**
 * Gambar latar tampilan Kaca. Foto pilihan disalin ke penyimpanan aplikasi (foto di galeri tidak
 * disentuh dan boleh dihapus): [SRC] salinan untuk diatur ulang posisinya, [BG] hasil potongan
 * seukuran layar yang dipakai sebagai latar. Lambat, panggil di luar thread utama.
 */
object UiPhoto {
    private const val TAG = "IngresParts"
    private const val SRC = "ui_foto_asli.jpg"
    private const val BG = "ui_foto_latar.jpg"
    /** Sisi terpanjang salinan foto (piksel). */
    private const val SRC_MAX = 2880

    private fun file(ctx: Context, name: String) = File(ctx.filesDir, name)

    /** Ada foto yang siap dipakai. Cepat, boleh di thread utama. */
    fun exists(ctx: Context): Boolean = file(ctx, BG).isFile

    fun hasSource(ctx: Context): Boolean = file(ctx, SRC).isFile

    /** Salin foto pilihan dari galeri; false bila tidak terbaca. */
    fun importFrom(ctx: Context, uri: Uri): Boolean =
        importSource(ctx, ImageDecoder.createSource(ctx.contentResolver, uri))

    /** Foto dari file cadangan; diperiksa dan disalin ulang seperti foto dari galeri. */
    fun importBytes(ctx: Context, jpeg: ByteArray): Boolean =
        importSource(ctx, ImageDecoder.createSource(ByteBuffer.wrap(jpeg)))

    /** Foto latar untuk file cadangan (JPEG), null bila tidak ada. */
    fun exportBytes(ctx: Context): ByteArray? {
        if (!exists(ctx)) return null
        return try {
            file(ctx, if (hasSource(ctx)) SRC else BG).readBytes()
        } catch (e: IOException) {
            Log.w(TAG, "Foto latar tidak terbaca", e)
            null
        }
    }

    private fun importSource(ctx: Context, source: ImageDecoder.Source): Boolean =
        try {
            val bmp =
                ImageDecoder.decodeBitmap(source) { d, info, _ ->
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                    val longest = maxOf(info.size.width, info.size.height)
                    if (longest > SRC_MAX) {
                        val s = SRC_MAX.toFloat() / longest
                        d.setTargetSize(
                            maxOf(1, Math.round(info.size.width * s)),
                            maxOf(1, Math.round(info.size.height * s)),
                        )
                    }
                }
            write(ctx, SRC, bmp).also { bmp.recycle() }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca foto latar", e)
            false
        }

    fun loadSource(ctx: Context): Bitmap? = decode(ctx, SRC)

    fun load(ctx: Context): Bitmap? = decode(ctx, BG)

    /** Potong foto menurut [crop] seukuran layar tegak [w] x [h], simpan sebagai latar. */
    fun render(ctx: Context, crop: PhotoCrop, w: Int, h: Int): Boolean {
        val src = loadSource(ctx) ?: return false
        return try {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val r = crop.rect(src.width, src.height, w, h)
            val from =
                Rect(
                    Math.round(r[0]),
                    Math.round(r[1]),
                    Math.round(r[2]).coerceAtMost(src.width),
                    Math.round(r[3]).coerceAtMost(src.height),
                )
            Canvas(out).drawBitmap(src, from, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
            write(ctx, BG, out).also { out.recycle() }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan foto latar", e)
            false
        } finally {
            src.recycle()
        }
    }

    fun delete(ctx: Context) {
        file(ctx, SRC).delete()
        file(ctx, BG).delete()
    }

    private fun decode(ctx: Context, name: String): Bitmap? =
        try {
            BitmapFactory.decodeFile(file(ctx, name).path)
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "Memori tidak cukup untuk foto latar", e)
            null
        }

    /** Tulis ke berkas sementara dulu, jadi foto lama tidak rusak bila gagal di tengah jalan. */
    private fun write(ctx: Context, name: String, bmp: Bitmap): Boolean {
        val tmp = file(ctx, "$name.tmp")
        val ok = tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        if (ok && tmp.renameTo(file(ctx, name))) return true
        tmp.delete()
        return false
    }

    /** Latar gaya Kaca tanpa foto: gelap dengan cahaya dan pita berwarna [accent]. */
    fun aurora(accent: Int, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val fw = w.toFloat()
        val fh = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        p.shader = LinearGradient(0f, 0f, fw, fh, mix(accent, 0.16f), mix(accent, 0.05f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, fw, fh, p)
        fun glow(x: Float, y: Float, r: Float, strength: Float) {
            p.shader = RadialGradient(x * fw, y * fh, r * fw, mix(accent, strength), mix(accent, strength) and 0xFFFFFF, Shader.TileMode.CLAMP)
            c.drawCircle(x * fw, y * fh, r * fw, p)
        }
        glow(0.92f, 0.08f, 0.75f, 0.62f)
        glow(0.05f, 0.42f, 0.60f, 0.40f)
        glow(0.80f, 0.88f, 0.85f, 0.50f)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        fun ribbon(y0: Float, y1: Float, y2: Float, y3: Float, width: Float, strength: Float) {
            p.shader =
                LinearGradient(
                    0f, 0f, fw, 0f,
                    intArrayOf(mix(accent, strength * 0.35f), mix(accent, strength), mix(accent, strength * 0.45f)),
                    null, Shader.TileMode.CLAMP,
                )
            p.strokeWidth = width * fw
            val path = Path()
            path.moveTo(-0.1f * fw, y0 * fh)
            path.cubicTo(0.3f * fw, y1 * fh, 0.6f * fw, y2 * fh, 1.1f * fw, y3 * fh)
            c.drawPath(path, p)
        }
        ribbon(0.30f, 0.16f, 0.46f, 0.22f, 0.10f, 0.58f)
        ribbon(0.62f, 0.44f, 0.74f, 0.52f, 0.05f, 0.80f)
        ribbon(0.90f, 0.72f, 1.00f, 0.80f, 0.14f, 0.45f)
        return bmp
    }

    /** Warna [accent] di atas hitam sekuat [t] (0..1). */
    private fun mix(accent: Int, t: Float): Int =
        Color.rgb(
            Math.round(Color.red(accent) * t),
            Math.round(Color.green(accent) * t),
            Math.round(Color.blue(accent) * t),
        )
}
