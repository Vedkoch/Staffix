// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** MiniMessage helper. Placeholder values are escaped so player-controlled text can't inject tags. */
public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Text() {}

    public static String fill(String s, Map<String, String> ph) {
        if (s == null) return "";
        if (ph != null) {
            for (Map.Entry<String, String> e : ph.entrySet()) {
                s = s.replace("{" + e.getKey() + "}", MM.escapeTags(String.valueOf(e.getValue())));
            }
        }
        return s;
    }

    /** Parse with italics turned off (item names/lore are italic by default). */
    public static Component item(String s, Map<String, String> ph) {
        return MM.deserialize(fill(s, ph)).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component parse(String s, Map<String, String> ph) {
        return MM.deserialize(fill(s, ph));
    }

    public static Component parse(String s) {
        return parse(s, null);
    }

    public static List<Component> itemList(List<String> lines, Map<String, String> ph) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(item(l, ph));
        return out;
    }

    public static String plain(Component c) {
        return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c);
    }
}
