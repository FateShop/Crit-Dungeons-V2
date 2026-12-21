package com.github.noamm9.untitled.autoclear;

import java.util.List;

/** Recognizes a populated loadout tooltip, including the selected variant supplied by the user. */
public final class LoadoutMenuState {
    public enum State { UNKNOWN, EQUIPABLE, SELECTED }

    public static State classify(String name, List<String> lore, int slot) {
        if (slot < 1 || slot > 9 || name == null || lore == null
                || !DungeonClearPolicy.plain(name).equals("Loadout " + slot)) return State.UNKNOWN;
        List<String> lines = lore.stream().map(DungeonClearPolicy::plain).map(String::trim).toList();
        // Absence of an equip line alone is insufficient: reject empty, locked and partial tooltips.
        if (!lines.contains("Right-click to edit")
                || List.of("Helmet:", "Chestplate:", "Leggings:", "Boots:", "Pet:",
                           "Power Stone:", "Tuning Template Slot:", "Favored Bait:").stream()
                   .anyMatch(prefix -> lines.stream().noneMatch(line -> line.startsWith(prefix)))) return State.UNKNOWN;
        return lines.contains("Left-click to equip!") ? State.EQUIPABLE : State.SELECTED;
    }
}
