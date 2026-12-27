#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
#
# Saklar animasi cas bawaan ROM di SystemUI (WiredChargingRippleController), untuk pilihan
# "Bawaan ROM / Ingres Parts / Mati" di Ingres Parts > Baterai > Animasi charger.
#
# Semua gaya cas ROM (riak Android, lingkaran, gaya milik ROM) dimulai dari startRipple(). Di awal
# fungsi itu Settings.System charging_animation dibaca: 0 = tidak diputar. Tanpa setelan, animasi
# sama dengan bawaan ROM. Bila startRipple() tidak dikenali, berkas tidak diubah dan keluar dengan
# kode 1. Aman dijalankan berulang.
#
# Usage: patch.py <pasang|lepas|status> <path ke frameworks/base>

import os
import re
import sys

RIPPLE = "packages/SystemUI/src/com/android/systemui/charging/WiredChargingRippleController.kt"
BEGIN, END = "// ingres-chargeanim:begin", "// ingres-chargeanim:end"
BLOCK = re.compile(r"^[ \t]*%s\n.*?^[ \t]*%s\n" % (BEGIN, END), re.S | re.M)
ANCHOR = "    fun startRipple() {\n"
CODE = """\
        %s
        if (android.provider.Settings.System.getIntForUser(context.contentResolver,
                "charging_animation", 1, android.os.UserHandle.USER_CURRENT) == 0) {
            return
        }
        %s
""" % (BEGIN, END)


def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def write(p, t):
    with open(p, "w", encoding="utf-8") as f:
        f.write(t)


def pasang(path):
    text = read(path)
    new = BLOCK.sub("", text)
    n = new.count(ANCHOR)
    if n != 1:
        raise ValueError("startRipple() ditemukan %d kali" % n)
    if "val context: Context" not in new:
        raise ValueError("context tidak ditemukan")
    new = new.replace(ANCHOR, ANCHOR + CODE)
    if new != text:
        write(path, new)
    return 0


def lepas(path):
    text = read(path)
    new = BLOCK.sub("", text)
    if new != text:
        write(path, new)
    return 0


def status(path):
    on = BLOCK.search(read(path)) is not None
    print("terpasang" if on else "tidak terpasang")
    return 0 if on else 1


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in ("pasang", "lepas", "status"):
        print("usage: patch.py <pasang|lepas|status> <path ke frameworks/base>", file=sys.stderr)
        return 2
    path = os.path.join(sys.argv[2], RIPPLE)
    if not os.path.isfile(path):
        print("chargeanim: tidak ada %s" % path, file=sys.stderr)
        return 1
    try:
        return {"pasang": pasang, "lepas": lepas, "status": status}[sys.argv[1]](path)
    except ValueError as e:
        print("chargeanim: %s" % e, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
