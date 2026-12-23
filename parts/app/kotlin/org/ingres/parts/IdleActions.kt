/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.util.Log
import org.ingres.parts.logic.IdleRules

/**
 * Hemat daya saat layar mati (Alat > Hemat daya layar mati). Semua method dipanggil di thread utama.
 *
 * - Lokasi & Bluetooth: dimatikan setelah layar mati prefs.idleRadiosMinutes menit, dinyalakan lagi
 *   saat layar menyala. Hanya yang dimatikan Ingres Parts yang dinyalakan lagi (ditandai di
 *   PartsPrefs, tetap benar walau proses mulai ulang). Bluetooth dibiarkan selama ada perangkat
 *   tersambung.
 * - Rapikan RAM: IdleRules.RAM_DELAY_MS setelah layar mati, bila memori tersedia rendah, Android
 *   diminta menjalankan perawatan memorinya sendiri (IActivityManager.performIdleMaintenance: memadatkan
 *   memori proses, sama seperti saat HP diam lama), paling sering sekali tiap IdleRules.RAM_COOLDOWN_MS.
 *
 * Pewaktu memakai AlarmManager (tetap berjalan saat CPU tidur; saat Doze dijalankan di jendela
 * perawatan berikutnya).
 */
class IdleActions(private val ctx: Context, private val prefs: PartsPrefs) {
    private val handler = Handler(Looper.getMainLooper())
    private val alarms: AlarmManager? = ctx.getSystemService(AlarmManager::class.java)
    private var screenOff = false
    private val radiosDue = AlarmManager.OnAlarmListener { onRadiosDue() }
    private val ramDue = AlarmManager.OnAlarmListener { onRamDue() }

    /** Saat app mulai: layar menyala dan ada yang dimatikan sebelumnya (HP mati/reboot saat layar mati). */
    fun onStart(screenOn: Boolean) {
        grantBluetooth()
        if (screenOn) restore()
    }

    fun onScreenOff() {
        screenOff = true
        if (prefs.idleRadios) schedule(radiosDue, prefs.idleRadiosMinutes * 60_000L)
        if (prefs.ramTidy) schedule(ramDue, IdleRules.RAM_DELAY_MS)
    }

    fun onScreenOn() {
        screenOff = false
        cancel(radiosDue)
        cancel(ramDue)
        restore()
    }

    /** Sakelar diubah di UI: pastikan izin Bluetooth ada sebelum layar mati berikutnya. */
    fun onSettingsChanged() {
        if (prefs.idleRadios) grantBluetooth()
    }

    private fun schedule(listener: AlarmManager.OnAlarmListener, delayMs: Long) {
        val am = alarms ?: return
        try {
            am.cancel(listener)
            am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + delayMs, TAG_ALARM, listener, handler)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menjadwalkan hemat daya layar mati", e)
        }
    }

    private fun cancel(listener: AlarmManager.OnAlarmListener) {
        try {
            alarms?.cancel(listener)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membatalkan jadwal", e)
        }
    }

    private fun onRadiosDue() {
        if (!screenOff || !prefs.idleRadios) return
        try {
            val lm = ctx.getSystemService(LocationManager::class.java)
            if (lm != null && lm.isLocationEnabled) {
                lm.setLocationEnabledForUser(false, Process.myUserHandle())
                prefs.idleLocationOff = true
                Log.i(TAG, "Layar mati lama: lokasi dimatikan")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mematikan lokasi", e)
        }
        try {
            val bm = ctx.getSystemService(BluetoothManager::class.java)
            val ad = bm?.adapter
            if (ad != null && ad.isEnabled && !bluetoothBusy(bm, ad)) {
                @Suppress("DEPRECATION")
                if (ad.disable()) {
                    prefs.idleBluetoothOff = true
                    Log.i(TAG, "Layar mati lama: Bluetooth dimatikan")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mematikan Bluetooth", e)
        }
    }

    /** Ada perangkat tersambung (audio, jam tangan BLE, dll.). Gagal membaca = dianggap sibuk. */
    private fun bluetoothBusy(bm: BluetoothManager, ad: BluetoothAdapter): Boolean =
        try {
            ad.connectionState != BluetoothAdapter.STATE_DISCONNECTED ||
                bm.getConnectedDevices(BluetoothProfile.GATT).isNotEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Status Bluetooth tidak terbaca, dibiarkan menyala", e)
            true
        }

    private fun restore() {
        if (prefs.idleLocationOff) {
            prefs.idleLocationOff = false
            try {
                ctx.getSystemService(LocationManager::class.java)?.setLocationEnabledForUser(true, Process.myUserHandle())
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyalakan lokasi lagi", e)
            }
        }
        if (prefs.idleBluetoothOff) {
            prefs.idleBluetoothOff = false
            try {
                @Suppress("DEPRECATION")
                ctx.getSystemService(BluetoothManager::class.java)?.adapter?.enable()
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyalakan Bluetooth lagi", e)
            }
        }
    }

    private fun onRamDue() {
        if (!screenOff || !prefs.ramTidy) return
        Thread {
            try {
                val am = ctx.getSystemService(ActivityManager::class.java) ?: return@Thread
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                val now = System.currentTimeMillis()
                if (!IdleRules.shouldTidyRam(mi.availMem, mi.totalMem, mi.lowMemory, prefs.ramTidyLast, now)) return@Thread
                idleMaintenance()
                prefs.ramTidyLast = now
                Log.i(TAG, "RAM dirapikan (tersedia ${mi.availMem / MB} dari ${mi.totalMem / MB} MB)")
            } catch (e: Exception) {
                Log.w(TAG, "Gagal merapikan RAM", e)
            }
        }.start()
    }

    /**
     * IActivityManager.performIdleMaintenance (izin SET_ACTIVITY_WATCHER): lewat refleksi supaya build
     * tidak gagal bila bentuknya berubah di versi Android lain; gagal = dilewati.
     */
    private fun idleMaintenance() {
        val service = ActivityManager::class.java.getMethod("getService").invoke(null) ?: return
        service.javaClass.getMethod("performIdleMaintenance").invoke(service)
    }

    /**
     * BLUETOOTH_CONNECT izin runtime: diberikan ke diri sendiri (GRANT_RUNTIME_PERMISSIONS), sama
     * seperti izin notifikasi di Notifier.
     */
    private fun grantBluetooth() {
        if (ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) return
        try {
            val pm = ctx.packageManager
            pm.javaClass
                .getMethod("grantRuntimePermission", String::class.java, String::class.java, UserHandle::class.java)
                .invoke(pm, ctx.packageName, Manifest.permission.BLUETOOTH_CONNECT, Process.myUserHandle())
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memberi izin Bluetooth", e)
        }
    }

    private companion object {
        const val TAG = "IngresParts"
        const val TAG_ALARM = "IngresParts:idle"
        const val MB = 1024L * 1024L
    }
}
