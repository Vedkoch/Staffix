// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Vedkoch

package dev.staffix.menu;

/**
 * Maps a player inventory index to a slot in our 54-slot replica, laid out like the real inventory.
 *
 * Player index: 0-8 hotbar, 9-35 storage, 36 boots, 37 leggings, 38 chestplate, 39 helmet, 40 offhand.
 * Replica: rows 0-2 = storage, row 3 = hotbar, row 4 = helmet, chest, legs, boots, offhand.
 */
public final class InvLayout {
    private InvLayout() {}

    public static int slotOf(int idx) {
        if (idx >= 9 && idx <= 35) return idx - 9;
        if (idx >= 0 && idx <= 8) return 27 + idx;
        return switch (idx) {
            case 39 -> 36; // helmet
            case 38 -> 37; // chestplate
            case 37 -> 38; // leggings
            case 36 -> 39; // boots
            case 40 -> 40; // offhand
            default -> -1;
        };
    }

    /** @return player inventory index for a replica slot, or -1 if the slot is decoration / a button */
    public static int idxOf(int slot) {
        if (slot >= 0 && slot <= 26) return slot + 9;
        if (slot >= 27 && slot <= 35) return slot - 27;
        return switch (slot) {
            case 36 -> 39;
            case 37 -> 38;
            case 38 -> 37;
            case 39 -> 36;
            case 40 -> 40;
            default -> -1;
        };
    }
}
