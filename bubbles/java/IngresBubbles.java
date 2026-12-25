/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.wm.shell.bubbles;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Build;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import java.util.concurrent.Executor;

/**
 * Gelembung ingres (setelannya di Ingres Parts): jumlah gelembung 5-50 dan pintu untuk garis tepi
 * layar. Kunci dan aksi di sini harus sama dengan logic/BubbleEdgeStyle.java di Ingres Parts.
 */
final class IngresBubbles {
    private static final String TAG = "IngresBubbles";

    /** Jumlah gelembung; 0 atau kosong = bawaan ROM. */
    private static final String KEY_MAX = "ingres_bubble_max";
    /** Diisi nomor build saat SystemUI mulai: Ingres Parts tahu ROM ini sudah ditambal. */
    private static final String KEY_READY = "ingres_bubbles_ready";
    private static final int MIN = 5;
    private static final int MAX = 50;

    /** Tanpa EXTRA_PACKAGE = buka/tutup gelembung; dengan = buka aplikasi itu sebagai gelembung. */
    private static final String ACTION = "org.ingres.parts.action.BUBBLES";
    private static final String EXTRA_PACKAGE = "package";
    private static final int RESULT_OK = 1;
    private static final int RESULT_EMPTY = 2;
    private static final int RESULT_FAILED = 3;

    private IngresBubbles() {}

    /** Pilihan pengguna, atau {@code rom} (jumlah yang muat di layar) bila tidak diatur. */
    static int max(Context context, int rom, boolean bubbleBar) {
        if (bubbleBar) return rom;
        final int v = Settings.Secure.getInt(context.getContentResolver(), KEY_MAX, 0);
        return v <= 0 ? rom : Math.max(MIN, Math.min(MAX, v));
    }

    static void start(Context context, BubbleController controller, BubbleData data,
            Executor main, boolean appBubbles, Runnable onMaxChanged) {
        try {
            final ContentResolver cr = context.getContentResolver();
            cr.registerContentObserver(Settings.Secure.getUriFor(KEY_MAX), false,
                    new ContentObserver(null) {
                        @Override
                        public void onChange(boolean selfChange, Uri uri) {
                            main.execute(onMaxChanged);
                        }
                    });
            // Hanya Ingres Parts dan aplikasi sistem lain (tanda tangan platform) yang bisa memanggil.
            context.registerReceiver(new Receiver(controller, data, main), new IntentFilter(ACTION),
                    android.Manifest.permission.STATUS_BAR_SERVICE, null,
                    Context.RECEIVER_EXPORTED);
            final String ready = Build.VERSION.INCREMENTAL + (appBubbles ? ";app" : ";");
            if (!ready.equals(Settings.Secure.getString(cr, KEY_READY))) {
                Settings.Secure.putString(cr, KEY_READY, ready);
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "Gelembung ingres tidak aktif", e);
        }
    }

    private static final class Receiver extends BroadcastReceiver {
        private final BubbleController mController;
        private final BubbleData mData;
        private final Executor mMain;

        Receiver(BubbleController controller, BubbleData data, Executor main) {
            mController = controller;
            mData = data;
            mMain = main;
        }

        @Override
        public void onReceive(Context context, Intent intent) {
            final boolean ordered = isOrderedBroadcast();
            final PendingResult result = goAsync();
            mMain.execute(() -> {
                int code = RESULT_FAILED;
                try {
                    code = handle(context, intent.getStringExtra(EXTRA_PACKAGE));
                } catch (RuntimeException e) {
                    Log.e(TAG, "Gagal membuka gelembung", e);
                } finally {
                    if (ordered) result.setResultCode(code);
                    result.finish();
                }
            });
        }

        private int handle(Context context, String pkg) {
            final KeyguardManager km = context.getSystemService(KeyguardManager.class);
            if (km != null && km.isKeyguardLocked()) return RESULT_FAILED;
            if (pkg != null) {
                final Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch == null) return RESULT_FAILED;
                launch.setPackage(pkg);
                mController.expandStackAndSelectBubble(launch,
                        UserHandle.of(ActivityManager.getCurrentUser()), null, null);
                return RESULT_OK;
            }
            if (mController.isStackExpanded()) {
                mController.collapseStack();
                return RESULT_OK;
            }
            if (!mData.hasBubbles()) return RESULT_EMPTY;
            if (mData.getSelectedBubble() instanceof Bubble) {
                mData.setExpanded(true);
            } else {
                mData.setSelectedBubbleAndExpandStack(mData.getBubbles().get(0));
            }
            return RESULT_OK;
        }
    }
}
