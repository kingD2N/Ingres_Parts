#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
#
# Efek kaca Ingres Parts di frameworks/base (EvoX Android 17, Lunaris Android 16):
#
#   - Animasi layar hidup: ScreenOnEffect.java, dipanggil DisplayPowerController. Memakai mesin
#     animasi layar mati ROM (ElectronBeam) yang diputar mundur.
#   - Dialog dan pop-up: blur layar di belakang dialog, kaca di semua aplikasi dan menu pop-up
#     (AxDialogBlurController milik ROM), animasi pegas (IngresWindowFx.java).
#   - Aplikasi transparan: jendela utama aplikasi mode gelap memperlihatkan wallpaper blur
#     (IngresGlass.java), latar gelapnya dibuat tembus pandang di hwui (IngresGlass.h).
#
# Semuanya mati sampai dinyalakan dari Ingres Parts. Semua tambalan hanya berupa sisipan bertanda;
# semua jangkar diperiksa dulu, dan bila ada yang tidak dikenali tidak satu berkas pun diubah
# (keluar dengan kode 1). Aman dijalankan berulang.
#
# Usage: patch.py <pasang|lepas|status> <path ke frameworks/base>

import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
BEGIN, END = "// ingres-glass:begin", "// ingres-glass:end"
BLOCK = re.compile(r"^[ \t]*%s\n.*?^[ \t]*%s\n" % (BEGIN, END), re.S | re.M)

POLICY = "core/java/com/android/internal/policy/"
DISPLAY = "services/core/java/com/android/server/display/"
WM = "services/core/java/com/android/server/wm/"
HWUI = "libs/hwui/"
BUBBLES = "libs/WindowManager/Shell/src/com/android/wm/shell/bubbles/"

COPIES = {
    "framework/IngresGlass.java": POLICY + "IngresGlass.java",
    "framework/IngresGlassConfig.java": POLICY + "IngresGlassConfig.java",
    "services/ScreenOnEffect.java": DISPLAY + "ScreenOnEffect.java",
    "services/IngresWindowFx.java": WM + "IngresWindowFx.java",
    "hwui/IngresGlass.h": HWUI + "IngresGlass.h",
}

BEFORE, AFTER = "sebelum", "sesudah"

SKIP_COVER = """\
        // Lapisan hitam tidak ikut tertangkap saat animasi layar hidup menyiapkan gambarnya.
        if (ScreenOnEffect.isEnabled()) mTransaction.setSkipScreenshot(mSurfaceControl, true);
"""
CROP = "        mTransaction.setWindowCrop(mSurfaceControl, mDisplayWidth, mDisplayHeight);\n"

# (berkas, jangkar, posisi, sisipan). Jangkar harus ada tepat satu kali. Bila susunannya berbeda
# antar ROM, jangkarnya berupa tuple pilihan dan tepat satu yang boleh cocok.
INSERTS = [
    # ---- Animasi layar hidup ----
    (DISPLAY + "ColorFade.java", CROP, AFTER, SKIP_COVER),
    (DISPLAY + "ElectronBeam.java", CROP, AFTER, SKIP_COVER),
    (
        DISPLAY + "ElectronBeam.java",
        "    public ElectronBeam(int displayId) {\n",
        BEFORE,
        """\
    // Animasi layar hidup (ScreenOnEffect): efek diputar mundur, dimulai dari hitam.
    private boolean mOpening;
    private float mOverlayAlpha = 1.0f;

    boolean prepareOpening(Context context, int mode) {
        mOpening = true;
        mOverlayAlpha = 1.0f;
        return prepare(context, mode);
    }

    void setOverlayAlpha(float alpha) {
        mOverlayAlpha = alpha;
    }

    /** Mengambil ulang isi layar: layar kunci bisa masih memudar masuk saat animasi dimulai. */
    boolean refreshOpening() {
        if (!mOpening || !mCreatedResources) return false;
        final DisplayInfo info = mDisplayManagerInternal.getDisplayInfo(mDisplayId);
        if (info == null || mSwapAxes != (info.rotation == Surface.ROTATION_90
                || info.rotation == Surface.ROTATION_270)) {
            return false;
        }
        final ScreenCaptureInternal.ScreenshotHardwareBuffer buffer = captureScreen();
        return buffer != null
                && hasProtectedContent(buffer.getHardwareBuffer()) == mLastWasProtectedContent
                && createSurfaceControl(buffer.containsSecureLayers())
                && setScreenshotTextureAndSetViewport(buffer, info.rotation);
    }

""",
    ),
    (
        DISPLAY + "ElectronBeam.java",
        "        if (mMode != MODE_WARM_UP) {\n            for (int i = 0; i < DEJANK_FRAMES; i++) {\n",
        BEFORE,
        """\
        if (mOpening) {
            for (int i = 0; i < DEJANK_FRAMES; i++) {
                draw(0.0f);
            }
            return true;
        }
""",
    ),
    (
        DISPLAY + "ElectronBeam.java",
        "        return showSurface(1.0f);\n",
        BEFORE,
        "        if (mOpening) return showSurface(mOverlayAlpha);\n",
    ),
    (
        DISPLAY + "DisplayPowerController.java",
        "    private int mScreenOffAnimation = SCREEN_OFF_FADE;\n",
        AFTER,
        "    private ScreenOnEffect mScreenOnEffect;\n",
    ),
    (
        DISPLAY + "DisplayPowerController.java",
        "        mPowerState = mInjector.getDisplayPowerState(mBlanker,\n",
        BEFORE,
        """\
        mScreenOnEffect = new ScreenOnEffect(mContext, mHandler, mDisplayId,
                mColorFadeEnabled && mDisplayId == Display.DEFAULT_DISPLAY);
""",
    ),
    (
        DISPLAY + "DisplayPowerController.java",
        "        // If there is already an animation in progress, don't interfere with it.\n",
        BEFORE,
        """\
        // Hanya dari layar yang benar-benar mati; bukan dari AOD atau sensor kedekatan.
        if (target != Display.STATE_ON) {
            mScreenOnEffect.cancel();
        } else if (mPowerState.getScreenState() == Display.STATE_OFF
                && mReportedScreenStateToPolicy == REPORTED_TO_POLICY_SCREEN_OFF) {
            mScreenOnEffect.arm();
        }
""",
    ),
    (
        DISPLAY + "DisplayPowerController.java",
        "            if (!setScreenState(Display.STATE_ON, reason)) {\n"
        "                return; // screen on blocked\n"
        "            }\n",
        AFTER,
        "            mScreenOnEffect.cover();\n",
    ),
    (
        DISPLAY + "DisplayPowerController.java",
        "                && mPowerState.waitUntilClean(mCleanListener);\n",
        AFTER,
        "        if (ready) mScreenOnEffect.play();\n",
    ),
    (
        DISPLAY + "DisplayPowerController.java",
        '        pw.println("  mScreenOffAnimation=" + mScreenOffAnimation);\n',
        AFTER,
        "        if (mScreenOnEffect != null) mScreenOnEffect.dump(pw);\n",
    ),
    # ---- Dialog dan pop-up ----
    (
        "core/java/android/app/Dialog.java",
        "        boolean restoreSoftInputMode = false;\n",
        BEFORE,
        "        com.android.internal.policy.IngresGlass.applyToDialog(mContext, l);\n",
    ),
    (
        "core/java/android/widget/PopupWindow.java",
        "        mWindowManager.addView(decorView, p);\n",
        BEFORE,
        """\
        final com.android.internal.policy.AxDialogBlurController glass =
                com.android.internal.policy.AxDialogBlurController.createPopup(
                        mContext, decorView, mWindowManager, p);
        if (glass != null) glass.attachToView();
""",
    ),
    (
        POLICY + "AxDialogBlurController.java",
        "    private static boolean isSupported(Context context) {\n",
        BEFORE,
        """\
    /** Menu pop-up (PopupWindow), null bila efeknya mati. */
    public static AxDialogBlurController createPopup(Context context, View view,
            WindowManager windowManager, WindowManager.LayoutParams params) {
        if (context == null || windowManager == null || !IngresGlass.popups(context)
                || !isSupported(context)) {
            return null;
        }
        return new AxDialogBlurController(context, view, null, params, windowManager);
    }

    private static boolean isSystem(Context context) {
        final ApplicationInfo app = context.getApplicationInfo();
        return app.isSystemApp() || app.isUpdatedSystemApp();
    }

""",
    ),
    (
        POLICY + "AxDialogBlurController.java",
        "        return (app.isSystemApp() || app.isUpdatedSystemApp())\n",
        BEFORE,
        """\
        if (!isSystem(context) && IngresGlass.dialogsInAllApps(context)) {
            return !ArrayUtils.contains(BLUR_EXCLUDED_PACKAGES, app.packageName)
                    && CrossWindowBlurListeners.CROSS_WINDOW_BLUR_SUPPORTED
                    && ActivityManager.isHighEndGfx()
                    && !SystemProperties.getBoolean("persist.sysui.disableBlur", false);
        }
""",
    ),
    (
        POLICY + "AxDialogBlurController.java",
        "    private void readSettings() {\n",
        AFTER,
        """\
        if (!isSystem(mContext)) {
            // Aplikasi biasa tidak boleh membaca DIALOG_BLUR_ENABLED (SecurityException).
            mCustomizationState = mCustomization.getState();
            mBlurEnabled = mCrossWindowBlurEnabled;
            mRadius = mBlurEnabled ? Math.round(MAX_BLUR_RADIUS_DP
                    * mContext.getResources().getDisplayMetrics().density) : 0;
            return;
        }
""",
    ),
    (
        POLICY + "AxDialogBlurController.java",
        "        if (mWindow != null && hadBackgrounds != hasBlurBackgrounds()) {\n",
        BEFORE,
        """\
        // Beberapa permukaan sekaligus (kepala dan isi terpisah) tidak dibulatkan satu per satu.
        if (mBackgrounds.size() == 1 && (mToastParams == null
                || mToastParams.type != WindowManager.LayoutParams.TYPE_TOAST)) {
            mBackgrounds.valueAt(0).applyIngresCorner();
        }
""",
    ),
    (
        POLICY + "AxDialogBlurController.java",
        "        public BackgroundRenderer copyForView(View view) {\n",
        BEFORE,
        """\
        // Sudut pilihan pengguna, -1 = bentuk dari aplikasinya.
        private float mIngresCorner = -1f;
        private boolean mIngresCornerDone;

        void applyIngresCorner() {
            if (mIngresCornerDone || mView.getWidth() == 0 || mView.getHeight() == 0) return;
            mIngresCornerDone = true;
            final float radius = IngresGlass.dialogCorner(mView.getContext());
            if (radius < 0) return;
            mBackground.mutate();
            mBackground.setBounds(0, 0, mView.getWidth(), mView.getHeight());
            mIngresCorner = IngresGlass.roundSurface(mView, surfaceDrawable(mBackground), radius);
        }

""",
    ),
    (
        POLICY + "AxDialogBlurController.java",
        "            if (drawBlur) {\n",
        BEFORE,
        """\
            if (mIngresCorner > 0 && !(surface instanceof GradientDrawable)) {
                cornerRadius = Math.min(mIngresCorner,
                        Math.min(surfaceBounds.width(), surfaceBounds.height()) / 2f);
            }
""",
    ),
    (
        WM + "WindowStateAnimator.java",
        (
            "                    a = mWin.mDisplayContent.mTransitionAnimation.loadAnimationAttr(\n"
            "                            mWin.mAttrs, attr);\n",
            # Lunaris 16.2: ROM punya animasi dialog sendiri; pilihan di Ingres Parts yang menang.
            "                        a = mWin.mDisplayContent.mTransitionAnimation.loadAnimationAttr(\n"
            "                                mWin.mAttrs, attr);\n"
            "                    }\n",
        ),
        AFTER,
        """\
                    if (transit == WindowManagerPolicy.TRANSIT_ENTER) {
                        a = IngresWindowFx.entrance(mWin.mAttrs, a);
                    }
""",
    ),
    (
        WM + "WindowManagerService.java",
        "        UiThread.getHandler().post(mSettingsObserver::loadSettings);\n",
        AFTER,
        "        IngresWindowFx.init(mContext);\n",
    ),
    # ---- Aplikasi transparan ----
    (
        POLICY + "PhoneWindow.java",
        "        // Inflate the window decor.\n",
        BEFORE,
        """\
        if (getContainer() == null && !mIsFloating && !mIsTranslucent
                && IngresGlass.applyToActivity(this, decor, mBackgroundDrawable)) {
            mBackgroundDrawable = IngresGlass.pageBackground(mBackgroundDrawable);
            mBackgroundFallbackDrawable = null;
        }
""",
    ),
    (
        POLICY + "DecorView.java",
        "    private boolean mIsDialogWindow;\n",
        AFTER,
        """\
    /** Kepekatan kartu bila jendela ini transparan (IngresGlass), -1 = jendela biasa. */
    private int mIngresGlassCard = -1;

    void setIngresGlass(int card) {
        mIngresGlassCard = card;
    }

    /** ForceDarkType khusus untuk hwui, 0 = jendela biasa atau mode terang. */
    public int getIngresGlassType() {
        return mIngresGlassCard >= 0 && getResources().getConfiguration().isNightModeActive()
                ? IngresGlassConfig.forceDarkType(mIngresGlassCard) : 0;
    }
""",
    ),
    (
        POLICY + "DecorView.java",
        "        final @InsetsType int type = state.attributes.insetsType;\n"
        "        state.present = state.attributes.isPresent(\n",
        BEFORE,
        "        if (mIngresGlassCard >= 0) color = Color.TRANSPARENT;\n",
    ),
    (
        "core/java/android/view/ViewRootImpl.java",
        "    public @ForceDarkType.ForceDarkTypeDef int determineForceDarkType() {\n",
        AFTER,
        """\
        if (mView instanceof DecorView) {
            final int glass = ((DecorView) mView).getIngresGlassType();
            if (glass != 0) return glass;
        }
""",
    ),
    (
        HWUI + "RenderNode.cpp",
        "void RenderNode::handleForceDark(android::uirenderer::TreeInfo* info) {\n",
        AFTER,
        """\
    if (CC_UNLIKELY(info && IngresGlass::isGlass(static_cast<int>(info->forceDarkType)))) {
        const IngresGlass glass{
                static_cast<float>(info->screenSize.width()),
                static_cast<float>(info->screenSize.height()),
                static_cast<float>(properties().getWidth()),
                static_cast<float>(properties().getHeight()),
                (static_cast<int>(info->forceDarkType) - IngresGlass::kGlassBase) / 100.0f,
                &info->canvasContext};
        mDisplayList.applyIngresGlass(glass);
        // Daftar yang ditarik melewati ujungnya direnggangkan langsung di tempat, lihat StretchEffect.h.
        IngresGlass::sInUse = true;
        Properties::setStretchEffectBehavior(StretchEffectBehavior::UniformScale);
        return;
    }
""",
    ),
    (
        HWUI + "effects/StretchEffect.h",
        '#include "Properties.h"\n',
        BEFORE,
        '#include "IngresGlass.h"\n',
    ),
    # Tanpa ini daftar yang sampai di ujung digambar dulu ke lapisan terpisah. Kartu kaca di lapisan itu
    # tidak bisa lagi menghapus latar gelap di belakangnya, jadi seluruh daftar tampak hitam sebentar.
    (
        HWUI + "effects/StretchEffect.h",
        "    bool requiresLayer() const {\n",
        AFTER,
        "        if (IngresGlass::sInUse) return false;\n",
    ),
    (
        HWUI + "pipeline/skia/RenderNodeDrawable.cpp",
        "            canvas->concat(\n"
        "                    stretch.makeLinearStretch(properties.getWidth(), properties.getHeight()));\n",
        BEFORE,
        """\
            // Isi yang direnggangkan tetap di dalam daftarnya, tidak menimpa judul di atasnya.
            if (IngresGlass::sInUse && properties.getClipToBounds()) {
                canvas->clipRect(SkRect::MakeWH(properties.getWidth(), properties.getHeight()));
            }
""",
    ),
    (
        HWUI + "DisplayList.h",
        "    /** Adds all relevant draw calls with fills to the given ColorArea */\n"
        "    void findFillAreas(ColorArea& accumulator) {\n",
        BEFORE,
        """\
    void applyIngresGlass(const IngresGlass& glass) {
        if (mImpl) {
            mImpl->applyIngresGlass(glass);
        }
    }

""",
    ),
    (
        HWUI + "pipeline/skia/SkiaDisplayList.h",
        "    /** Adds all relevant draw calls with fills to the given ColorArea */\n",
        BEFORE,
        "    void applyIngresGlass(const IngresGlass& glass) { mDisplayList.applyIngresGlass(glass); }\n\n",
    ),
    (
        HWUI + "RecordingCanvas.h",
        '#include "CanvasTransform.h"\n',
        AFTER,
        '#include "IngresGlass.h"\n',
    ),
    (
        HWUI + "RecordingCanvas.h",
        "    void applyColorTransform(ColorTransform transform);\n",
        AFTER,
        "    void applyIngresGlass(const IngresGlass& glass);\n",
    ),
    (
        HWUI + "RecordingCanvas.cpp",
        "void DisplayListData::findFillAreas(ColorArea& accumulator) {\n",
        BEFORE,
        """\
typedef void (*ingres_glass_fn)(const void*, const IngresGlass*);

enum class GlassShape { Fill, Mask, Frame };

static void applyGlassToPaint(const IngresGlass& glass, SkPaint& paint, float w, float h,
                              GlassShape shape) {
    if (paint.getStyle() != SkPaint::kFill_Style || paint.getShader() || paint.getImageFilter() ||
        paint.getMaskFilter()) {
        return;
    }
    const auto mode = paint.asBlendMode();
    if (!mode || (*mode != SkBlendMode::kSrcOver && *mode != SkBlendMode::kSrc)) return;

    const SkColor4f color = paint.getColor4f();
    // Drawable berwarna tint: yang terlihat adalah hasil color filter.
    SkColor4f seen = color;
    if (paint.getColorFilter()) {
        sk_sp<SkColorSpace> srgb = SkColorSpace::MakeSRGB();
        seen = paint.getColorFilter()->filterColor4f(color, srgb.get(), srgb.get());
    }
    const float alpha = shape == GlassShape::Frame
            ? glass.alphaForMask(seen.fR, seen.fG, seen.fB, seen.fA)
            : glass.alphaFor(seen.fR, seen.fG, seen.fB, seen.fA, w, h, shape == GlassShape::Mask);
    if (alpha < 0) return;
    paint.setAlphaf(color.fA * alpha);
    paint.setBlendMode(SkBlendMode::kSrc);
}

template <class T>
constexpr ingres_glass_fn ingresGlassForOp() {
    if constexpr (std::is_same_v<T, DrawPaint>) {
        // drawColor: mengisi seluruh RenderNode.
        return [](const void* opRaw, const IngresGlass* glass) {
            const T* op = reinterpret_cast<const T*>(opRaw);
            applyGlassToPaint(*glass, const_cast<SkPaint&>(op->paint), glass->nodeWidth,
                              glass->nodeHeight, GlassShape::Fill);
        };
    } else if constexpr (std::is_same_v<T, DrawRect> || std::is_same_v<T, DrawRRect> ||
                         std::is_same_v<T, DrawPath>) {
        return [](const void* opRaw, const IngresGlass* glass) {
            const T* op = reinterpret_cast<const T*>(opRaw);
            const std::optional<SkRect> bounds = op->getConservativeBounds();
            if (!bounds) return;
            applyGlassToPaint(*glass, const_cast<SkPaint&>(op->paint), bounds->width(),
                              bounds->height(),
                              std::is_same_v<T, DrawRRect> ? GlassShape::Fill : GlassShape::Mask);
        };
    } else if constexpr (std::is_same_v<T, DrawDRRect>) {
        return [](const void* opRaw, const IngresGlass* glass) {
            const T* op = reinterpret_cast<const T*>(opRaw);
            applyGlassToPaint(*glass, const_cast<SkPaint&>(op->paint), 0, 0, GlassShape::Frame);
        };
    } else {
        return nullptr;
    }
}

#define X(T) ingresGlassForOp<T>(),
static const ingres_glass_fn ingres_glass_fns[] = {
#include "DisplayListOps.in"
};
#undef X

void DisplayListData::applyIngresGlass(const IngresGlass& glass) {
    this->map(ingres_glass_fns, &glass);
}

""",
    ),
]

# Kelompok tambahan (berkas, [(jangkar, posisi, sisipan), ...]): dipasang utuh bila semua jangkarnya
# ada, dilewati utuh bila ROM-nya tidak punya bagian itu.
OPTIONAL = [
    # Lunaris 16.2 membatasi redup dialog kaca ke 25%, slider redup di Ingres Parts jadi tidak berpengaruh.
    (POLICY + "AxDialogBlurController.java", [(
        "        final boolean reduceDim = hasBlurBackgrounds() && shouldDrawBlur();\n",
        BEFORE,
        "        if (IngresGlass.controlsDim(mContext)) return;\n",
    )]),
    # Gelembung: selama animasi buka/tutup, aplikasi digambar di atas wadahnya. Latar wadah yang pekat
    # terlihat hitam di balik aplikasi transparan, lalu berubah jadi kaca saat animasi selesai.
    (BUBBLES + "BubbleExpandedView.java", [
        (
            "    void applyThemeAttrs() {\n",
            BEFORE,
            """\
    private void updateIngresBackground() {
        final boolean clear = !mIsOverflow
                && com.android.internal.policy.IngresGlass.appsEnabled(mContext);
        mExpandedViewContainer.setBackgroundColor(
                clear ? android.graphics.Color.TRANSPARENT : mBackgroundColorFloating);
    }

""",
        ),
        (
            "        mExpandedViewContainer.setBackgroundColor(mBackgroundColorFloating);\n",
            AFTER,
            "        updateIngresBackground();\n",
        ),
        (
            "        mTaskView.setZOrderedOnTop(onTop, true /* allowDynamicChange */);\n",
            BEFORE,
            "        updateIngresBackground();\n",
        ),
    ]),
    # Pindah antar gelembung: potret aplikasi yang ditinggalkan ikut tembus pandang, bukan hitam.
    (BUBBLES + "BubbleStackView.java", [(
        "        mAnimatingOutSurfaceView.setZOrderOnTop(true);\n",
        AFTER,
        "        mAnimatingOutSurfaceView.getHolder().setFormat(android.graphics.PixelFormat.TRANSLUCENT);\n",
    )]),
]


def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def write(p, t):
    with open(p, "w", encoding="utf-8") as f:
        f.write(t)


def files():
    return list(dict.fromkeys(i[0] for i in INSERTS))


def lepas(base):
    for name in dict.fromkeys(files() + [o[0] for o in OPTIONAL]):
        p = os.path.join(base, name)
        if not os.path.isfile(p):
            continue
        text = read(p)
        new = BLOCK.sub("", text)
        if new != text:
            write(p, new)
    for dst in COPIES.values():
        p = os.path.join(base, dst)
        if os.path.isfile(p):
            os.remove(p)
    return 0


def pasang(base):
    texts = {}
    for name in files():
        p = os.path.join(base, name)
        if not os.path.isfile(p):
            raise ValueError("tidak ada %s" % name)
        texts[name] = BLOCK.sub("", read(p))
    extra = []
    for name, items in OPTIONAL:
        p = os.path.join(base, name)
        if name not in texts:
            if not os.path.isfile(p):
                continue
            texts[name] = BLOCK.sub("", read(p))
        if all(texts[name].count(a) == 1 for a, _, _ in items):
            extra += [(name, a, w, c) for a, w, c in items]
    for name, anchors, where, code in INSERTS + extra:
        anchors = (anchors,) if isinstance(anchors, str) else anchors
        found = [a for a in anchors for _ in range(texts[name].count(a))]
        if len(found) != 1:
            raise ValueError("%s: jangkar ditemukan %d kali: %s" % (name, len(found), anchors[0].strip().split("\n")[0]))
        anchor = found[0]
        indent = re.match(r"[ \t]*", code).group(0)
        block = "%s%s\n%s%s%s\n" % (indent, BEGIN, code, indent, END)
        texts[name] = texts[name].replace(anchor, block + anchor if where == BEFORE else anchor + block)
    for name, text in texts.items():
        p = os.path.join(base, name)
        if read(p) != text:
            write(p, text)
    for src, dst in COPIES.items():
        s, d = os.path.join(HERE, src), os.path.join(base, dst)
        if not os.path.isfile(d) or read(d) != read(s):
            shutil.copyfile(s, d)
    return 0


def status(base):
    on = all(os.path.isfile(os.path.join(base, d)) for d in COPIES.values()) and all(
        BEGIN in read(os.path.join(base, n)) for n in files()
    )
    print("terpasang" if on else "tidak terpasang")
    return 0 if on else 1


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in ("pasang", "lepas", "status"):
        print("usage: patch.py <pasang|lepas|status> <path ke frameworks/base>", file=sys.stderr)
        return 2
    try:
        return {"pasang": pasang, "lepas": lepas, "status": status}[sys.argv[1]](sys.argv[2])
    except (OSError, ValueError) as e:
        print("glass: %s" % e, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
