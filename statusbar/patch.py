#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
"""Status bar 2 baris: pasang / lepas tambalan SystemUI.

Pakai: patch.py pasang|lepas|status <folder SystemUI>
  (mis. frameworks/base/packages/SystemUI)

Tidak ada view yang dipindah: hanya kelas tiga LinearLayout di status_bar.xml dan system_icons.xml
diganti kelas Rows* (paket com.android.systemui.statusbar.ingres). Selama setelan mati, kelas itu
sama dengan LinearLayout biasa. Semua diperiksa dulu; bila layout ROM tidak dikenali tidak ada
berkas yang diubah (keluar 1).
"""
import os
import re
import sys
import xml.dom.minidom
import xml.parsers.expat

HERE = os.path.dirname(os.path.abspath(__file__))
LOGIC = os.path.join(HERE, "../parts/app/java/org/ingres/parts/logic/StatusBarRows.java")
PKG = "com.android.systemui.statusbar.ingres"
JAVA_DIR = "src/com/android/systemui/statusbar/ingres"
VALUES = "res/values/ingres_status_bar_rows.xml"
JAVA = ["RowsState", "RowsClock", "RowsTint", "RowsEngine", "RowsStartLayout", "RowsEndLayout", "RowsSystemIcons"]
BAR = "res/layout/status_bar.xml"
ICONS = "res/layout/system_icons.xml"
KEYGUARD_LL = "com.android.keyguard.AlphaOptimizedLinearLayout"
# (berkas, id elemen, kelas asli, kelas pengganti)
SWAPS = [
    (BAR, "status_bar_start_side_except_heads_up", "LinearLayout", PKG + ".RowsStartLayout"),
    (BAR, "status_bar_end_side_content", KEYGUARD_LL, PKG + ".RowsEndLayout"),
    (ICONS, "system_icons", "LinearLayout", PKG + ".RowsSystemIcons"),
]
# View yang dibagi per baris; bila salah satu tidak ada, susunan ROM ini berbeda.
NEEDED = {
    BAR: ["clock", "notification_icon_area", "network_speed_left_container",
          "ongoing_activity_chip_primary", "ongoing_activity_chip_secondary", "user_switcher_container"],
    ICONS: ["statusIcons", "right_clock_layout", "clock_right"],
}
VALUES_XML = """<?xml version="1.0" encoding="utf-8"?>
<!-- Status bar 2 baris (Ingres Parts). Ingres Parts menampilkan pengaturannya bila bool ini ada. -->
<resources>
    <bool name="ingres_status_bar_rows">true</bool>
</resources>
"""
TOKEN = re.compile(r"<!--.*?-->|<\?.*?\?>|<(/?)([\w.]+)((?:\s+[\w:]+\s*=\s*\"[^\"]*\")*)\s*(/?)>", re.S)


def swap(text, view_id, old, new):
    """Ganti nama elemen ber-id [view_id] (tag buka dan tutupnya) dari [old] ke [new]."""
    stack, found = [], []
    for m in TOKEN.finditer(text):
        name = m.group(2)
        if not name:
            continue
        if m.group(1):
            if not stack or stack[-1][0] != name:
                raise ValueError("susunan tag tidak dikenali di </%s>" % name)
            opened = stack.pop()
            if opened[1]:
                found.append((opened[2], m.span(2)))
        elif not m.group(4):
            hit = re.search(r'android:id\s*=\s*"@\+?id/%s"' % re.escape(view_id), m.group(3)) is not None
            if hit and name != old:
                raise ValueError("%s memakai <%s>, bukan <%s>" % (view_id, name, old))
            stack.append((name, hit, m.span(2)))
    if stack or len(found) != 1:
        raise ValueError("%s tidak ditemukan tepat satu kali" % view_id)
    (a, b), (c, d) = found[0]
    return text[:a] + new + text[b:c] + new + text[d:]


def revert_text(text):
    for _, _, old, new in SWAPS:
        text = text.replace(new, old)
    return text


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if os.path.isfile(path) and read(path) == text:
        return
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)


def revert(root):
    for rel in (BAR, ICONS):
        p = os.path.join(root, rel)
        if os.path.isfile(p):
            write(p, revert_text(read(p)))
    for name in JAVA + ["StatusBarRows"]:
        p = os.path.join(root, JAVA_DIR, name + ".java")
        if os.path.isfile(p):
            os.remove(p)
    if os.path.isdir(os.path.join(root, JAVA_DIR)) and not os.listdir(os.path.join(root, JAVA_DIR)):
        os.rmdir(os.path.join(root, JAVA_DIR))
    p = os.path.join(root, VALUES)
    if os.path.isfile(p):
        os.remove(p)


def apply(root):
    out = {}
    for rel in (BAR, ICONS):
        text = revert_text(read(os.path.join(root, rel)))
        for view_id in NEEDED[rel]:
            if not re.search(r'"@\+?id/%s"' % view_id, text):
                raise ValueError("%s: tidak ada %s" % (rel, view_id))
        for f, view_id, old, new in SWAPS:
            if f == rel:
                text = swap(text, view_id, old, new)
        xml.dom.minidom.parseString(text.encode("utf-8"))
        out[rel] = text
    if not re.search(r"class AlphaOptimizedLinearLayout extends LinearLayout",
                     read(os.path.join(root, "src/com/android/keyguard/AlphaOptimizedLinearLayout.java"))):
        raise ValueError("AlphaOptimizedLinearLayout berubah")
    logic = read(LOGIC)
    if logic.count("package org.ingres.parts.logic;") != 1:
        raise ValueError("StatusBarRows.java tidak dikenali")
    out[JAVA_DIR + "/StatusBarRows.java"] = logic.replace("package org.ingres.parts.logic;", "package %s;" % PKG)
    for name in JAVA:
        out[JAVA_DIR + "/%s.java" % name] = read(os.path.join(HERE, "java", name + ".java"))
    out[VALUES] = VALUES_XML
    for rel, text in out.items():
        write(os.path.join(root, rel), text)


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in ("pasang", "lepas", "status"):
        sys.exit(__doc__)
    cmd, root = sys.argv[1:]
    if not os.path.isfile(os.path.join(root, BAR)):
        sys.exit("status bar 2 baris: %s tidak ada di %s" % (BAR, root))
    if cmd == "status":
        print("terpasang" if PKG in read(os.path.join(root, BAR)) else "tidak")
    elif cmd == "lepas":
        revert(root)
    else:
        try:
            apply(root)
        except (ValueError, OSError, xml.parsers.expat.ExpatError) as e:
            revert(root)
            sys.exit("status bar 2 baris: %s" % e)


if __name__ == "__main__":
    main()
