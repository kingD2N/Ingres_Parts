#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 kingD2N
# SPDX-License-Identifier: Apache-2.0
"""Status bar 2 baris: pasang / lepas tambalan SystemUI.

Pakai: patch.py pasang|lepas|status <folder SystemUI>
  (mis. frameworks/base/packages/SystemUI)

Tidak ada view yang dipindah: hanya kelas tiga LinearLayout di status_bar.xml dan system_icons.xml
diganti kelas Rows* (paket com.android.systemui.statusbar.ingres). Selama setelan mati, kelas itu
sama dengan LinearLayout biasa. View yang hanya ada di sebagian ROM (jam kanan, kecepatan internet,
chip) ditulis ke RowsIds.java sesuai layout ROM ini, jadi berlaku untuk Android 16 dan 17. Semua
diperiksa dulu; bila layout ROM tidak dikenali tidak ada berkas yang diubah (keluar 1).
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
# RROS punya status bar 2 baris sendiri (DualRowLayout, turunan LinearLayout). Di sana kelas Rows*
# diturunkan dari DualRowLayout, jadi bawaan RROS tetap utuh dan pengguna memilih salah satunya.
NATIVE_LL = "com.android.systemui.rr.statusbar.DualRowLayout"
NATIVE_FILE = "src/com/android/systemui/rr/statusbar/DualRowLayout.java"
NATIVE_KEY = "use_dual_statusbar_mod"
NATIVE_USER = "src/com/android/systemui/rr/statusbar/DualRowOptions.java"


def swaps(native):
    """(berkas, id elemen, kelas asli, kelas pengganti)"""
    base = NATIVE_LL if native else "LinearLayout"
    return [
        (BAR, "status_bar_start_side_except_heads_up", base, PKG + ".RowsStartLayout"),
        (BAR, "status_bar_end_side_content", KEYGUARD_LL, PKG + ".RowsEndLayout"),
        (ICONS, "system_icons", base, PKG + ".RowsSystemIcons"),
    ]


# View wajib; bila salah satu tidak ada, susunan ROM ini berbeda.
NEEDED = {
    BAR: ["clock", "notification_icon_area"],
    ICONS: ["system_icons", "statusIcons"],
}
# Tempat chip aktivitas: view sendiri (Android 16) atau wadah bersama ikon notifikasi (Android 17).
CHIPS = ["ongoing_activity_chip_primary", "start_side_notif_and_chip_container"]
# Isi RowsIds.java: (nama, id). Yang tidak ada di layout ROM ini bernilai 0 (tidak pernah cocok).
IDS = [
    ("CLOCK", "clock"),
    ("NET_SPEED", "network_speed_left_container"),
    ("CHIP_1", "ongoing_activity_chip_primary"),
    ("CHIP_2", "ongoing_activity_chip_secondary"),
    ("CHIP_3", "now_bar_chip"),
    ("CHIP_AREA", "start_side_notif_and_chip_container"),
    ("TRAFFIC_START", "network_traffic_holder_start"),
    ("WEATHER", "status_bar_weather_start"),
    ("USER_SWITCHER", "user_switcher_container"),
    ("SYSTEM_ICONS", "system_icons"),
    ("STATUS_ICONS", "statusIcons"),
    ("RIGHT_CLOCK", "right_clock_layout"),
    ("CLOCK_RIGHT", "clock_right"),
]
IDS_JAVA = """/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 *
 * Dibuat statusbar/patch.py dari layout ROM ini. 0 = view itu tidak ada.
 */

package %s;

import com.android.systemui.res.R;

final class RowsIds {
%s
    /** Settings.System sakelar status bar 2 baris bawaan ROM, null = ROM tidak punya. */
    static final String NATIVE_KEY = %s;

    private RowsIds() {}
}
"""
VALUES_XML = """<?xml version="1.0" encoding="utf-8"?>
<!-- Status bar 2 baris (Ingres Parts). Ingres Parts menampilkan pengaturannya bila bool ini ada. -->
<resources>
    <bool name="ingres_status_bar_rows">true</bool>
%s</resources>
"""
# Diisi hanya bila ROM punya status bar 2 baris sendiri: Ingres Parts lalu menawarkan pilihan
# "Bawaan ROM" atau "Ingres Parts".
VALUES_NATIVE = """    <string name="ingres_status_bar_rows_native" translatable="false">%s</string>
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


def has_id(text, view_id):
    return re.search(r'android:id\s*=\s*"@\+?id/%s"' % re.escape(view_id), text) is not None


def with_includes(root, text):
    """[text] ditambah id akar tiap layout yang disertakan lewat <include> tanpa id sendiri."""
    for tag in re.findall(r"<include\b[^>]*>", text):
        name = re.search(r'layout\s*=\s*"@layout/(\w+)"', tag)
        if not name or "android:id" in tag:
            continue
        path = os.path.join(root, "res/layout/%s.xml" % name.group(1))
        if os.path.isfile(path):
            first = re.search(r"<[\w.]+[^>]*>", re.sub(r"<!--.*?-->|<\?.*?\?>", "", read(path), flags=re.S))
            text += "".join(re.findall(r'android:id\s*=\s*"[^"]*"', first.group(0))) if first else ""
    return text


def ids_java(layouts, native=False):
    """RowsIds.java untuk [layouts] (isi status_bar.xml dan system_icons.xml, sudah tanpa komentar)."""
    rows = ["    static final int %s = %s;\n" % (name, "R.id." + i if has_id(layouts, i) else "0") for name, i in IDS]
    return IDS_JAVA % (PKG, "".join(rows), '"%s"' % NATIVE_KEY if native else "null")


def native_rows(root):
    """True bila ROM ini punya status bar 2 baris sendiri (RROS)."""
    return os.path.isfile(os.path.join(root, NATIVE_FILE))


def check_native(root):
    java = read(os.path.join(root, NATIVE_FILE))
    if "public class DualRowLayout extends LinearLayout {" not in java \
            or "public DualRowLayout(Context context, AttributeSet attrs)" not in java:
        raise ValueError("DualRowLayout berubah")
    if "Settings.System.USE_DUAL_STATUSBAR_MOD" not in read(os.path.join(root, NATIVE_USER)):
        raise ValueError("sakelar status bar 2 baris bawaan ROM berubah")


def rebase(java):
    """Kelas Rows* turunan LinearLayout menjadi turunan DualRowLayout bawaan ROM."""
    for old, new in (("import android.widget.LinearLayout;", "import %s;" % NATIVE_LL),
                     (" extends LinearLayout {", " extends DualRowLayout {")):
        if java.count(old) != 1:
            raise ValueError("kelas Rows* tidak dikenali")
        java = java.replace(old, new)
    return java


def revert_text(text, native):
    for _, _, old, new in swaps(native):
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
    native = native_rows(root)
    for rel in (BAR, ICONS):
        p = os.path.join(root, rel)
        if os.path.isfile(p):
            write(p, revert_text(read(p), native))
    for name in JAVA + ["StatusBarRows", "RowsIds"]:
        p = os.path.join(root, JAVA_DIR, name + ".java")
        if os.path.isfile(p):
            os.remove(p)
    if os.path.isdir(os.path.join(root, JAVA_DIR)) and not os.listdir(os.path.join(root, JAVA_DIR)):
        os.rmdir(os.path.join(root, JAVA_DIR))
    p = os.path.join(root, VALUES)
    if os.path.isfile(p):
        os.remove(p)


def apply(root):
    out, layouts = {}, ""
    native = native_rows(root)
    if native:
        check_native(root)
    for rel in (BAR, ICONS):
        text = revert_text(read(os.path.join(root, rel)), native)
        plain = re.sub(r"<!--.*?-->", "", text, flags=re.S)
        for view_id in NEEDED[rel]:
            if not has_id(plain, view_id):
                raise ValueError("%s: tidak ada %s" % (rel, view_id))
        if rel == BAR and not any(has_id(plain, c) for c in CHIPS):
            raise ValueError("%s: tempat chip aktivitas tidak dikenali" % rel)
        layouts += with_includes(root, plain)
        for f, view_id, old, new in swaps(native):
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
        java = read(os.path.join(HERE, "java", name + ".java"))
        out[JAVA_DIR + "/%s.java" % name] = rebase(java) if native and name in ("RowsStartLayout", "RowsSystemIcons") else java
    out[JAVA_DIR + "/RowsIds.java"] = ids_java(layouts, native)
    out[VALUES] = VALUES_XML % (VALUES_NATIVE % NATIVE_KEY if native else "")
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
