#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
#
# Menambahkan DPI / lebar-dp minimal / skala font per aplikasi ke frameworks/base, lewat jalur
# override Configuration per aplikasi yang sama dengan bahasa & mode gelap per aplikasi:
#
#   - PerAppDpi.java disalin ke services/.../server/wm/ (baca Settings.Secure "ingres_per_app_dpi",
#     di-cache dengan observer).
#   - ConfigurationContainer.applyAppSpecificDpi(density, swDp, fontX100) ditambahkan (0 = ikut sistem).
#   - PackageConfigPersister.updateConfigIfNeeded memanggilnya untuk tiap aplikasi.
#
# Aplikasi tanpa entri mendapat 0/0/0, jadi sama persis seperti bawaan ROM. Susunan yang tidak
# dikenali dilewati tanpa menggagalkan build. Aman dijalankan berulang.
#
# Usage: patch.py <pasang|lepas|status> <path ke frameworks/base>

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
WM = "services/core/java/com/android/server/wm"
CC = WM + "/ConfigurationContainer.java"
PCP = WM + "/PackageConfigPersister.java"
DST = WM + "/PerAppDpi.java"

BEGIN = "// ingres-dpi:begin"
END = "// ingres-dpi:end"

# Disisipkan di ConfigurationContainer tepat sebelum applyAppSpecificConfig.
CC_ANCHOR = "    public boolean applyAppSpecificConfig(@Nullable Integer nightMode,"
CC_METHOD = """    %s
    /**
     * Ingres: density, lebar-dp minimal, dan skala font per aplikasi (0 = ikut sistem). Jalur sama
     * dengan applyAppSpecificConfig (bahasa/mode gelap per aplikasi).
     */
    public boolean applyAppSpecificDpi(int densityDpi, int smallestScreenWidthDp, int fontScaleX100) {
        mRequestsTmpConfig.setTo(getRequestedOverrideConfiguration());
        boolean changed = false;
        final int d = densityDpi > 0 ? densityDpi : Configuration.DENSITY_DPI_UNDEFINED;
        if (mRequestsTmpConfig.densityDpi != d) {
            mRequestsTmpConfig.densityDpi = d;
            changed = true;
        }
        final int sw = smallestScreenWidthDp > 0 ? smallestScreenWidthDp
                : Configuration.SMALLEST_SCREEN_WIDTH_DP_UNDEFINED;
        if (mRequestsTmpConfig.smallestScreenWidthDp != sw) {
            mRequestsTmpConfig.smallestScreenWidthDp = sw;
            changed = true;
        }
        final float fs = fontScaleX100 > 0 ? fontScaleX100 / 100f : 0f;
        if (mRequestsTmpConfig.fontScale != fs) {
            mRequestsTmpConfig.fontScale = fs;
            changed = true;
        }
        if (changed) {
            onRequestedOverrideConfigurationChanged(mRequestsTmpConfig);
        }
        return changed;
    }
    %s
""" % (BEGIN, END)

# Disisipkan di PackageConfigPersister setelah blok if/else applyAppSpecificConfig.
PCP_ANCHOR = """            } else {
                container.applyAppSpecificConfig(null, null, null);
            }
"""
PCP_INSERT = """            } else {
                container.applyAppSpecificConfig(null, null, null);
            }
            %s
            int[] ingresDpi = PerAppDpi.get(mAtm.mContext, packageName);
            container.applyAppSpecificDpi(ingresDpi[0], ingresDpi[1], ingresDpi[2]);
            %s
""" % (BEGIN, END)


def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def write(p, t):
    with open(p, "w", encoding="utf-8") as f:
        f.write(t)


def strip_block(text):
    """Buang blok BEGIN..END (beserta barisnya) di mana pun."""
    out = []
    skip = False
    for line in text.splitlines(keepends=True):
        if BEGIN in line:
            skip = True
            continue
        if END in line:
            skip = False
            continue
        if not skip:
            out.append(line)
    return "".join(out)


def status(root):
    patched = os.path.isfile(os.path.join(root, DST)) and BEGIN in read(os.path.join(root, CC))
    print("per-app-dpi: %s" % ("terpasang" if patched else "belum"))
    return 0


def lepas(root):
    dst = os.path.join(root, DST)
    if os.path.isfile(dst):
        os.remove(dst)
    for rel in (CC, PCP):
        p = os.path.join(root, rel)
        if os.path.isfile(p):
            t = read(p)
            if BEGIN in t:
                write(p, strip_block(t))
    return 0


def pasang(root):
    cc = os.path.join(root, CC)
    pcp = os.path.join(root, PCP)
    for p in (cc, pcp):
        if not os.path.isfile(p):
            raise ValueError("tidak ada %s" % os.path.relpath(p, root))

    # Idempoten: lepas dulu kalau sudah ada.
    lepas(root)

    cc_text = read(cc)
    if CC_ANCHOR not in cc_text:
        raise ValueError("ConfigurationContainer: applyAppSpecificConfig tidak dikenali")
    pcp_text = read(pcp)
    if PCP_ANCHOR not in pcp_text:
        raise ValueError("PackageConfigPersister: updateConfigIfNeeded tidak dikenali")
    if "Context mContext" not in read(os.path.join(root, WM + "/ActivityTaskManagerService.java")):
        raise ValueError("ActivityTaskManagerService: mContext tidak dikenali")

    write(cc, cc_text.replace(CC_ANCHOR, CC_METHOD + CC_ANCHOR, 1))
    write(pcp, pcp_text.replace(PCP_ANCHOR, PCP_INSERT, 1))
    # Salin kelas framework.
    import shutil
    shutil.copyfile(os.path.join(HERE, "java", "PerAppDpi.java"), os.path.join(root, DST))
    return 0


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in ("pasang", "lepas", "status"):
        print("usage: patch.py <pasang|lepas|status> <path ke frameworks/base>", file=sys.stderr)
        return 2
    cmd, root = sys.argv[1], sys.argv[2]
    if not os.path.isdir(root):
        print("bukan folder: %s" % root, file=sys.stderr)
        return 2
    return {"pasang": pasang, "lepas": lepas, "status": status}[cmd](root)


if __name__ == "__main__":
    sys.exit(main())
