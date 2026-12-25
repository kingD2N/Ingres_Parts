#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
#
# Gelembung (bubble) di frameworks/base, diatur di Ingres Parts:
#
#   - Jumlah gelembung 5-50 (Settings.Secure ingres_bubble_max), bukan hanya yang muat di layar.
#   - Baris gelembung yang lebih panjang dari layar bisa digeser (IngresBubbleRow).
#   - Pintu untuk garis tepi Ingres Parts: buka/tutup gelembung, buka aplikasi sebagai gelembung
#     (IngresBubbles).
#   - RecentTasks: aplikasi di gelembung tidak ikut dihitung di batas 48 aplikasi terbuka, supaya
#     gelembung lama tidak ditutup sistem.
#
# Tanpa setelan, jumlah dan susunan gelembung sama dengan bawaan ROM. Semua jangkar diperiksa dulu;
# bila ada yang tidak dikenali, tidak satu berkas pun diubah dan keluar dengan kode 1. Aman
# dijalankan berulang.
#
# Usage: patch.py <pasang|lepas|status> <path ke frameworks/base>

import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SHELL = "libs/WindowManager/Shell/src/com/android/wm/shell/bubbles/"
POSITIONER = SHELL + "BubblePositioner.java"
STACK = SHELL + "BubbleStackView.java"
CONTROLLER = SHELL + "BubbleController.java"
RECENTS = "services/core/java/com/android/server/wm/RecentTasks.java"
CLASSES = ["IngresBubbles.java", "IngresBubbleRow.java"]
FILES = [POSITIONER, STACK, CONTROLLER, RECENTS]

BEGIN, END = "// ingres-bubbles:begin", "// ingres-bubbles:end"
BLOCK = re.compile(r"^[ \t]*%s\n.*?^[ \t]*%s\n" % (BEGIN, END), re.S | re.M)

# Bayangan gelembung yang ditarik: tidak ikut membesar bersama jumlah gelembung.
MAX_Z = "mPositioner.getMaxBubbles() * mBubbleElevation"
MIN_Z = "Math.min(mPositioner.getMaxBubbles(), 5) * mBubbleElevation"

# Batas aplikasi terbuka di RecentTasks: Android 16, Android 17.
LIMITS = [
    ("while (recentsCount > mGlobalMaxNumTasks) {", "while (recentsCount > mGlobalMaxNumTasks + ingresBubbles) {"),
    ("if (mTasks.size() <= mGlobalMaxNumTasks) {", "if (mTasks.size() <= mGlobalMaxNumTasks + ingresBubbles) {"),
]


def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def write(p, t):
    with open(p, "w", encoding="utf-8") as f:
        f.write(t)


def clean(text):
    text = BLOCK.sub("", text).replace(MIN_Z, MAX_Z)
    for a, b in LIMITS:
        text = text.replace(b, a)
    return text


def block(code):
    """Bungkus kode dengan penanda, indentasi mengikuti baris pertamanya."""
    pad = re.match(r"[ \t]*", code).group()
    return "%s%s\n%s%s%s\n" % (pad, BEGIN, code, pad, END)


def at(text, name, anchor, code, where="sesudah", start=0):
    """Sisipkan kode di jangkar yang harus ada tepat satu kali (dari posisi start)."""
    n = text.count(anchor, start)
    if n != 1:
        raise ValueError("%s: jangkar ditemukan %d kali: %s" % (os.path.basename(name), n, anchor.strip()))
    i = text.index(anchor, start) + (len(anchor) if where == "sesudah" else 0)
    return text[:i] + block(code) + text[i:]


def in_method(text, name, owner, method, code):
    """Sisipkan kode di awal method pertama bernama `method` sesudah `owner`."""
    o = text.find(owner)
    m = re.compile(r"\b%s\([^{;]*\{\n" % method).search(text, o) if o >= 0 else None
    if m is None or m.start() - o > 40000:
        raise ValueError("%s: %s tidak ditemukan" % (os.path.basename(name), method))
    return text[:m.end()] + block(code) + text[m.end():]


def positioner(t):
    n = POSITIONER
    t = at(t, n, "    private int mMaxBubbles;\n", """\
    final IngresBubbleRow mIngresRow = new IngresBubbleRow();
""")
    t = at(t, n, "        mMaxBubbles = calculateMaxBubbles();\n", """\
        mMaxBubbles = IngresBubbles.max(mContext, mMaxBubbles, mShowingInBubbleBar);
""")
    t = at(t, n, "    public float getPointerPosition(float bubblePosition) {\n", """\
        bubblePosition = mIngresRow.clampPointer(bubblePosition);
""")
    t = at(t, n, "        return rowStart;\n", """\
        if (!areBubblesBottomAligned()) {
            final boolean vertical = showBubblesVertically();
            return mIngresRow.start(rowStart, expandedStackSize,
                    (vertical ? mPositionRect.top : mPositionRect.left) + mExpandedViewPadding,
                    (vertical ? mPositionRect.bottom : mPositionRect.right) - mExpandedViewPadding,
                    mBubbleSize + mSpacingBetweenBubbles, mBubbleSize, vertical,
                    !vertical && mDeviceConfig.isRtl(), state);
        }
""", "sebelum")
    t = at(t, n, "        final float rowTop = getBubbleRowStart(state);\n", """\
        if (mIngresRow.scrolls()) {
            return rowTop + index * (mBubbleSize + mSpacingBetweenBubbles);
        }
""")
    t = in_method(t, n, "public float getZTranslation", "getZTranslation", """\
        if (!isOverflow && mMaxBubbles > mDefaultMaxBubbles) {
            // Urutan tetap terjaga tanpa bayangan yang makin besar.
            return isExpanded
                    ? mDefaultMaxBubbles * (1f - index / (mMaxBubbles + 1f))
                    : index < NUM_VISIBLE_WHEN_RESTING
                            ? (mDefaultMaxBubbles * mBubbleElevation) - index
                            : 0;
        }
""")
    return t


def stack(t):
    n = STACK
    listener = "mBubbleTouchListener = new RelativeTouchListener() {"
    if t.count(listener) != 1 or t.count(MAX_Z) != 1:
        raise ValueError("BubbleStackView.java: penangan sentuhan tidak dikenali")
    t = t.replace(MAX_Z, MIN_Z)
    t = in_method(t, n, listener, "onDown", """\
            mPositioner.mIngresRow.onDown();
""")
    t = in_method(t, n, listener, "onMove", """\
            if (!mIsExpansionAnimating && !mShowedUserEducationInTouchListenerActive
                    && mPositioner.mIngresRow.onMove(mIsExpanded, dx, dy)) {
                if (mMagnetizedObject != null) {
                    onDraggingEnded();
                    mExpandedAnimationController.onGestureFinished();
                }
                ingresRowMoved();
                return;
            }
""")
    t = in_method(t, n, listener, "onUp", """\
            if (mPositioner.mIngresRow.onUp(velX, velY)) return;
""")
    t = in_method(t, n, listener, "onCancel", """\
            mPositioner.mIngresRow.onDown();
""")
    t = in_method(t, n, "    private void setExpanded(boolean shouldExpand, boolean", "setExpanded", """\
        if (shouldExpand && !mIsExpanded) mPositioner.mIngresRow.reset();
""")
    t = in_method(t, n, "    public StackViewState getState() {", "getState", """\
        mPositioner.mIngresRow.mStack = this;
""")
    t = at(t, n, "        mBubbleOverflow.getIconView().setOnClickListener((View v) -> {\n", """\
        mBubbleOverflow.getIconView().setOnTouchListener(mPositioner.mIngresRow.mOverflowTouch);
""", "sebelum")
    end = t.rstrip().rfind("}")
    return t[:end] + block("""\
    /** Baris gelembung sedang digeser: gelembung dan penunjuk ikut saat itu juga. */
    void ingresRowMoved() {
        if (!mIsExpanded || mIsExpansionAnimating) return;
        mBubbleContainer.cancelAllAnimationsOfProperties(
                DynamicAnimation.TRANSLATION_X, DynamicAnimation.TRANSLATION_Y);
        mExpandedAnimationController.snapToExpandedState();
        updatePointerPosition(false /* forIme */);
    }

    /** Baris berpindah karena gelembung lain dipilih: gelembung menyusul dengan animasi. */
    void ingresRowSettle() {
        if (!mIsExpanded || mIsExpansionAnimating) return;
        mExpandedAnimationController.onOrientationChanged();
        updatePointerPosition(false /* forIme */);
    }
""") + t[end:]


def controller(t):
    flag = re.search(r"\b(\w+FlagHelper)\.enableCreateAnyBubble\(\)", t)
    if flag is None:
        raise ValueError("BubbleController.java: gelembung aplikasi tidak dikenali")
    return in_method(t, CONTROLLER, "    protected void onInit() {", "onInit", """\
        IngresBubbles.start(mContext, this, mBubbleData, mMainExecutor,
                %s.enableCreateAnyBubble(), () -> {
                    mBubblePositioner.update(DeviceConfig.create(mContext, mWindowManager));
                    mBubbleData.onMaxBubblesChanged();
                });
""" % flag.group(1))


def recents(t):
    n = sum(t.count(a) for a, _ in LIMITS)
    if n != 1:
        raise ValueError("RecentTasks.java: batas aplikasi ditemukan %d kali" % n)
    for a, b in LIMITS:
        t = t.replace(a, b)
    return at(t, RECENTS, """\
            // Defer trimming inactive recent tasks until we are unfrozen
            return;
        }
""", """\
        // Hanya aplikasi di luar gelembung yang dihitung dan dibuang.
        final int ingresBubbles = (int) mTasks.stream().filter(ingres -> ingres.getWindowingMode()
                == android.app.WindowConfiguration.WINDOWING_MODE_MULTI_WINDOW).count();
        for (int i = mTasks.size() - 1;
                i >= 0 && mTasks.size() - ingresBubbles > mGlobalMaxNumTasks; i--) {
            final Task task = mTasks.get(i);
            if (task.getWindowingMode()
                    != android.app.WindowConfiguration.WINDOWING_MODE_MULTI_WINDOW
                    && isTrimmable(task)) {
                mTasks.remove(i);
                notifyTaskRemoved(task, true /* wasTrimmed */, false /* killProcess */);
            }
        }
""")


def lepas(root):
    for name in FILES:
        p = os.path.join(root, name)
        if os.path.isfile(p):
            t = read(p)
            c = clean(t)
            if c != t:
                write(p, c)
    for c in CLASSES:
        p = os.path.join(root, SHELL + c)
        if os.path.isfile(p):
            os.remove(p)
    return 0


def pasang(root):
    lepas(root)
    out = {}
    for name, edit in zip(FILES, (positioner, stack, controller, recents)):
        p = os.path.join(root, name)
        if not os.path.isfile(p):
            raise ValueError("tidak ada %s" % name)
        out[name] = edit(read(p))
    for name, text in out.items():
        write(os.path.join(root, name), text)
    for c in CLASSES:
        shutil.copyfile(os.path.join(HERE, "java", c), os.path.join(root, SHELL + c))
    return 0


def status(root):
    ok = all(os.path.isfile(os.path.join(root, SHELL + c)) for c in CLASSES) and all(
        os.path.isfile(os.path.join(root, n)) and BEGIN in read(os.path.join(root, n)) for n in FILES
    )
    print("bubbles: %s" % ("terpasang" if ok else "belum"))
    return 0


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in ("pasang", "lepas", "status"):
        print("usage: patch.py <pasang|lepas|status> <path ke frameworks/base>", file=sys.stderr)
        return 2
    cmd, root = sys.argv[1], sys.argv[2]
    if not os.path.isdir(root):
        print("bukan folder: %s" % root, file=sys.stderr)
        return 2
    try:
        return {"pasang": pasang, "lepas": lepas, "status": status}[cmd](root)
    except ValueError as e:
        print("bubbles: %s" % e, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
