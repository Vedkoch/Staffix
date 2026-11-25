// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

/** Small helpers for reading loosely-typed YAML maps and formatting. */
public final class Util {
    private Util() {}

    public static String str(Map<?, ?> m, String key, String def) {
        Object o = m.get(key);
        return o == null ? def : String.valueOf(o);
    }

    public static long lng(Map<?, ?> m, String key, long def) {
        Object o = m.get(key);
        return o instanceof Number n ? n.longValue() : def;
    }

    public static int intv(Map<?, ?> m, String key, int def) {
        Object o = m.get(key);
        return o instanceof Number n ? n.intValue() : def;
    }

    public static double dbl(Map<?, ?> m, String key, double def) {
        Object o = m.get(key);
        return o instanceof Number n ? n.doubleValue() : def;
    }

    public static boolean bool(Map<?, ?> m, String key, boolean def) {
        Object o = m.get(key);
        return o instanceof Boolean b ? b : def;
    }

    public static String date(String pattern, long millis) {
        try {
            return new SimpleDateFormat(pattern).format(new Date(millis));
        } catch (IllegalArgumentException ex) {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(millis));
        }
    }
}
