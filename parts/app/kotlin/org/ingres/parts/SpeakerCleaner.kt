/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.UUID
import org.ingres.parts.logic.Tone

/**
 * Membersihkan speaker: nada 165 Hz selama 30 detik lewat speaker HP (bukan headset),
 * dengan volume media dinaikkan sementara lalu dikembalikan.
 *
 * Efek global (Dolby Atmos, JamesDSP) dilewati selama nada berbunyi: tuning speaker Dolby membatasi
 * nada rendah yang keras (bass DRC + regulator), jadi nada 165 Hz bisa terdengar sangat kecil.
 */
class SpeakerCleaner(private val ctx: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private var track: AudioTrack? = null
    private var savedVolume = -1
    /** Efek global yang sedang dimatikan sementara (dinyalakan lagi di [stop]). */
    private val bypassed = ArrayList<AudioEffect>()
    var onStateChanged: ((Boolean) -> Unit)? = null

    val isRunning: Boolean
        get() = track != null

    private val stopRunnable = Runnable { stop() }

    fun start() {
        if (track != null) return
        try {
            val pcm = Tone.oneSecond(Tone.SAMPLE_RATE, Tone.FREQUENCY_HZ, 0.9f)
            val t =
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(Tone.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
            t.write(pcm, 0, pcm.size)
            t.setLoopPoints(0, pcm.size, -1)
            speaker()?.let { t.setPreferredDevice(it) }
            savedVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 0)
            track = t
            bypassEffects()
            t.play()
            handler.postDelayed(stopRunnable, Tone.DURATION_SECONDS * 1000L)
            onStateChanged?.invoke(true)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memutar nada pembersih", e)
            stop()
        }
    }

    fun stop() {
        handler.removeCallbacks(stopRunnable)
        track?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // sudah berhenti
            }
            it.release()
        }
        track = null
        if (savedVolume >= 0) {
            try {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, savedVolume, 0)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengembalikan volume", e)
            }
            savedVolume = -1
        }
        restoreEffects()
        onStateChanged?.invoke(false)
    }

    /**
     * Ambil kendali efek global (sesi 0) dengan prioritas lebih tinggi, lalu matikan bila sedang
     * menyala. Setelan pengguna di aplikasi Dolby/JamesDSP tidak diubah.
     */
    private fun bypassEffects() {
        val available = AudioEffect.queryEffects()?.map { it.uuid } ?: return
        for (uuid in GLOBAL_EFFECTS) {
            if (uuid !in available) continue
            var fx: AudioEffect? = null
            try {
                fx = AudioEffect(AudioEffect.EFFECT_TYPE_NULL, uuid, EFFECT_PRIORITY, 0)
                if (fx.getEnabled() && fx.setEnabled(false) == AudioEffect.SUCCESS) {
                    bypassed += fx
                    Log.i(TAG, "Efek $uuid dilewati selama membersihkan speaker")
                } else {
                    fx.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Efek $uuid tidak bisa dilewati", e)
                fx?.release()
            }
        }
    }

    /**
     * Nyalakan lagi sebelum dilepas: AudioFlinger mewariskan status nyala/mati ke pemilik
     * sebelumnya (aplikasi Dolby/JamesDSP) saat kendali dikembalikan.
     */
    private fun restoreEffects() {
        for (fx in bypassed) {
            try {
                fx.setEnabled(true)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyalakan lagi efek suara", e)
            }
            fx.release()
        }
        bypassed.clear()
    }

    private fun speaker(): AudioDeviceInfo? =
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        }

    private companion object {
        const val TAG = "IngresPartsSpeaker"
        /** Di atas prioritas aplikasi Dolby (100) dan JamesDSP. */
        const val EFFECT_PRIORITY = 1000
        val GLOBAL_EFFECTS =
            listOf(
                UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa"), // Dolby DAP
                UUID.fromString("f27317f4-c984-4de6-9a90-545759495bf2"), // JamesDSP
            )
    }
}
