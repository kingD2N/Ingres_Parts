#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
#
# DPI / lebar-dp minimal / skala font per aplikasi di frameworks/base (dipilih di Ingres Parts):
#
#   - PerAppDpi.java disalin ke services/.../server/wm/.
#   - ActivityTaskManagerService.retrieveSettings memuat setelannya (Settings sudah siap di sini).
#   - ActivityRecord dan WindowProcessController menerapkannya di akhir resolveOverrideConfiguration.
#   - WindowManagerService dan WindowContextListenerController menerapkannya ke window context
#     (isi web Chrome/WebView membaca density dari sini, bukan dari activity).
#
# Aplikasi yang tidak diatur tidak disentuh. Semua jangkar diperiksa dulu; bila ada yang tidak
# dikenali, tidak satu berkas pun diubah dan keluar dengan kode 1. Aman dijalankan berulang.
#
# Usage: patch.py <pasang|lepas|status> <path ke frameworks/base>

import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
WM = "services/core/java/com/android/server/wm/"
DST = WM + "PerAppDpi.java"
MARK = "// ingres-dpi"

# (berkas, jangkar, baris sisipan, "sebelum" / "sesudah"): tepat satu jangkar, tepat satu kali.
INSERTS = [
    (
        "ActivityTaskManagerService.java",
        ["    public void retrieveSettings(ContentResolver resolver) {\n"],
        "        PerAppDpi.init(mContext); %s\n",
        "sesudah",
    ),
    (
        "ActivityRecord.java",
        [
            "        mResolveConfigHint.resetTmpOverrides();\n",  # Android 16
            "        sandboxPolicy.resetTmpOverrides();\n",  # Android 17
        ],
        "        PerAppDpi.apply(packageName, resolvedConfig, newParentConfiguration, %s\n"
        "                mAtmService.getGlobalConfiguration()); %s\n",
        "sebelum",
    ),
    (
        "WindowProcessController.java",
        [
            "                false /* hasCompatDisplayInsets */,\n"
            "                null /* task */);\n"
        ],
        "        PerAppDpi.apply(mInfo.packageName, resolvedConfig, newParentConfig, %s\n"
        "                newParentConfig); %s\n",
        "sesudah",
    ),
]

# (berkas, regex, pengganti, jumlah minimal): baris asli disimpan di komentar supaya bisa dilepas.
WRAPS = [
    (
        "WindowManagerService.java",
        re.compile(r"return new WindowContextInfo\((da|dc|windowToken)\.getConfiguration\(\),"),
        r"return new WindowContextInfo(PerAppDpi.forProcess(wpc, \1.getConfiguration()),",
        2,
    ),
    (
        "WindowContextListenerController.java",
        re.compile(r"final Configuration config = (mContainer)\.getConfiguration\(\);"),
        r"final Configuration config = PerAppDpi.forProcess(mWpc, \1.getConfiguration());",
        1,
    ),
]
UNWRAP = re.compile(r"PerAppDpi\.forProcess\((?:wpc|mWpc), (\w+\.getConfiguration\(\))\)")

# Berkas yang ditambal versi pertama (25/12/2026); hanya dibersihkan.
OLD = ["ConfigurationContainer.java", "PackageConfigPersister.java"]
OLD_BLOCK = re.compile(r"^[ \t]*// ingres-dpi:begin\n.*?^[ \t]*// ingres-dpi:end\n", re.S | re.M)


def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def write(p, t):
    with open(p, "w", encoding="utf-8") as f:
        f.write(t)


def names():
    return [i[0] for i in INSERTS] + [w[0] for w in WRAPS]


def clean(text):
    text = OLD_BLOCK.sub("", text)
    text = "".join(l for l in text.splitlines(keepends=True) if MARK not in l)
    return UNWRAP.sub(r"\1", text)


def lepas(root):
    for name in names() + OLD:
        p = os.path.join(root, WM + name)
        if os.path.isfile(p):
            t = read(p)
            c = clean(t)
            if c != t:
                write(p, c)
    dst = os.path.join(root, DST)
    if os.path.isfile(dst):
        os.remove(dst)
    return 0


def pasang(root):
    lepas(root)
    out = {}
    for name in names():
        p = os.path.join(root, WM + name)
        if not os.path.isfile(p):
            raise ValueError("tidak ada %s" % name)
        out[name] = read(p)
    for name, anchors, line, where in INSERTS:
        n = sum(out[name].count(a) for a in anchors)
        if n != 1:
            raise ValueError("%s: jangkar ditemukan %d kali" % (name, n))
        anchor = next(a for a in anchors if a in out[name])
        line = line.replace("%s", MARK)
        out[name] = out[name].replace(anchor, line + anchor if where == "sebelum" else anchor + line)
    for name, rx, repl, need in WRAPS:
        out[name], n = rx.subn(repl, out[name])
        if n < need:
            raise ValueError("%s: window context ditemukan %d kali" % (name, n))
    for name, text in out.items():
        write(os.path.join(root, WM + name), text)
    shutil.copyfile(os.path.join(HERE, "java", "PerAppDpi.java"), os.path.join(root, DST))
    return 0


def status(root):
    ok = os.path.isfile(os.path.join(root, DST))
    for name in names():
        p = os.path.join(root, WM + name)
        ok = ok and os.path.isfile(p) and "PerAppDpi." in read(p)
    print("per-app-dpi: %s" % ("terpasang" if ok else "belum"))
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
        print("per-app-dpi: %s" % e, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
