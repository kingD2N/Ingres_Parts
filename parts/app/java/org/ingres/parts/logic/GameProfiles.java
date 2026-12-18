/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.Map;
import java.util.TreeMap;

/**
 * Profil per game: game tertentu boleh memakai thermal, mode warna, sentuhan 480 Hz, overlay, dan
 * crosshair yang berbeda dari setelan Mode game. Bawaan setiap isian = ikut setelan Mode game.
 *
 * <p>Disimpan satu string: {@code pkg=thermal:warna:sentuh:overlay[:crosshair];pkg2=...}. Isian
 * crosshair hanya ditulis bila bukan "ikut Mode game" (format lama 4 isian tetap terbaca). Profil
 * yang semua isiannya ikut Mode game tidak disimpan. Gaya crosshair per game ada di Crosshair.
 */
public final class GameProfiles {
    /** Thermal: ikut "Thermal saat main game". Selain ini: kunci ThermalProfile atau KEY_FOLLOW. */
    public static final String THERMAL_GAME = "game";
    /** Mode warna: ikut "Mode warna saat main game". ColorModes.FOLLOW = tidak diubah. */
    public static final int COLOR_GAME = -2;
    /** Sakelar (sentuhan, overlay, crosshair): ikut Mode game / mati / nyala. */
    public static final int SWITCH_GAME = -1;
    public static final int OFF = 0;
    public static final int ON = 1;

    private GameProfiles() {}

    public static final class Profile {
        public static final Profile DEFAULT = new Profile(THERMAL_GAME, COLOR_GAME, SWITCH_GAME, SWITCH_GAME, SWITCH_GAME);

        public final String thermal;
        public final int color;
        public final int touch;
        public final int overlay;
        public final int crosshair;

        public Profile(String thermal, int color, int touch, int overlay) {
            this(thermal, color, touch, overlay, SWITCH_GAME);
        }

        public Profile(String thermal, int color, int touch, int overlay, int crosshair) {
            this.thermal = normalizeThermal(thermal);
            this.color = color < COLOR_GAME ? COLOR_GAME : color;
            this.touch = normalizeSwitch(touch);
            this.overlay = normalizeSwitch(overlay);
            this.crosshair = normalizeSwitch(crosshair);
        }

        public boolean isDefault() {
            return THERMAL_GAME.equals(thermal) && color == COLOR_GAME && touch == SWITCH_GAME && overlay == SWITCH_GAME
                    && crosshair == SWITCH_GAME;
        }

        public Profile withThermal(String v) {
            return new Profile(v, color, touch, overlay, crosshair);
        }

        public Profile withColor(int v) {
            return new Profile(thermal, v, touch, overlay, crosshair);
        }

        public Profile withTouch(int v) {
            return new Profile(thermal, color, v, overlay, crosshair);
        }

        public Profile withOverlay(int v) {
            return new Profile(thermal, color, touch, v, crosshair);
        }

        public Profile withCrosshair(int v) {
            return new Profile(thermal, color, touch, overlay, v);
        }

        String encode() {
            String base = thermal + ':' + color + ':' + touch + ':' + overlay;
            return crosshair == SWITCH_GAME ? base : base + ':' + crosshair;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Profile)) return false;
            Profile p = (Profile) o;
            return thermal.equals(p.thermal) && color == p.color && touch == p.touch && overlay == p.overlay
                    && crosshair == p.crosshair;
        }

        @Override
        public int hashCode() {
            return (((thermal.hashCode() * 31 + color) * 31 + touch) * 31 + overlay) * 31 + crosshair;
        }
    }

    static String normalizeThermal(String v) {
        if (ThermalProfile.KEY_FOLLOW.equals(v) || ThermalProfile.fromKeyOrNull(v) != null) return v;
        return THERMAL_GAME;
    }

    static int normalizeSwitch(int v) {
        return v == OFF || v == ON ? v : SWITCH_GAME;
    }

    public static Map<String, Profile> decode(String raw) {
        Map<String, Profile> out = new TreeMap<>();
        if (raw == null) return out;
        for (String entry : raw.split(";")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String pkg = entry.substring(0, eq).trim();
            String[] f = entry.substring(eq + 1).trim().split(":", -1);
            if (!GameList.isValidPackage(pkg) || (f.length != 4 && f.length != 5)) continue;
            try {
                int cross = f.length == 5 ? Integer.parseInt(f[4]) : SWITCH_GAME;
                Profile p = new Profile(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), cross);
                if (!p.isDefault()) out.put(pkg, p);
            } catch (NumberFormatException e) {
                // isian rusak: lewati
            }
        }
        return out;
    }

    public static String encode(Map<String, Profile> profiles) {
        StringBuilder b = new StringBuilder();
        if (profiles == null) return "";
        for (Map.Entry<String, Profile> e : new TreeMap<>(profiles).entrySet()) {
            Profile p = e.getValue();
            if (p == null || p.isDefault() || !GameList.isValidPackage(e.getKey())) continue;
            if (b.length() > 0) b.append(';');
            b.append(e.getKey()).append('=').append(p.encode());
        }
        return b.toString();
    }

    /** Profil game {@code pkg}, atau {@link Profile#DEFAULT}. */
    public static Profile get(Map<String, Profile> profiles, String pkg) {
        Profile p = profiles == null || pkg == null ? null : profiles.get(pkg);
        return p == null ? Profile.DEFAULT : p;
    }

    /** Kunci thermal game ini: isian profil, atau setelan "Thermal saat main game". */
    public static String thermalKey(Profile p, String gameKey) {
        return THERMAL_GAME.equals(p.thermal) ? gameKey : p.thermal;
    }

    /** Mode warna game ini: isian profil, atau setelan "Mode warna saat main game". */
    public static int colorMode(Profile p, int gameColor) {
        return p.color == COLOR_GAME ? gameColor : p.color;
    }

    /** Sakelar game ini: isian profil, atau setelan Mode game. */
    public static boolean flag(int v, boolean game) {
        return v == ON || (v == SWITCH_GAME && game);
    }

    /** Membalik sakelar dari Game Toolbox: isian profil dibalik bila ada, selain itu {@code SWITCH_GAME}. */
    public static int toggled(int v) {
        return v == ON ? OFF : v == OFF ? ON : SWITCH_GAME;
    }
}
