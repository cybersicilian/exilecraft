package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile_core.vanity.VanityLayout;

/**
 * Where everything sits in the inventory, in the texture's pixels (slot positions are a slot's top-left item pixel,
 * one inside its well). The top is vanilla's (armour, the player, the offhand) with your own 3x3 grid; below it the
 * worn pack's four rows, then a head line (the sort control), your own three rows and the hotbar, so every slot you
 * can carry shows at once. The accessory column stands left of the panel, an eye gutter left of each place; the vanity
 * strip right of it. {@code tools/gui/dusk_textures.py} draws the texture to these numbers.
 */
public final class InventoryLayout {
    public static final int WIDTH = 176, HEIGHT = 254;
    public static final int SLOT = 18, LEFT = 8;
    public static final int ARMOR_X = 8, ARMOR_Y = 8;
    public static final int OFFHAND_X = 77, OFFHAND_Y = 62;
    /** Your own grid, 3x3 at most ({@code CraftGrid.HAND_MAX}); cells past its ring show blocked. */
    public static final int CRAFT_X = 80, CRAFT_Y = 8, CRAFT_SIZE = 3, RESULT_X = 152, RESULT_Y = 26;
    /** The Ledger's button, over the result, its edge in line with the result's well. */
    public static final int LEDGER_X = RESULT_X - 1, LEDGER_Y = CRAFT_Y - 1;
    /** The pack's top row; rows open from the bottom (nearest your own row) up. */
    public static final int PACK_Y = 84, PACK_ROWS = 4;
    /** The head line over your own rows (the sort control's y), your own three rows (slots 9-35) and the hotbar. */
    public static final int HEAD_Y = 159, OWN_Y = 172, OWN_ROWS = 3, HOTBAR_Y = 230;
    /** The accessory column: its first slot, and how many fit before the next column starts to its left. */
    public static final int COLUMN_X = -21, COLUMN_Y = 8, COLUMN_SLOTS = 10, COLUMN_STEP = 35;
    /** The vanity strip right of the panel: each place beside its armour row with its dye, the cape's pair below. */
    public static final VanityLayout VANITY = VanityLayout.strip(WIDTH, ARMOR_Y);
    public static final int VANITY_ROWS = 5;

    private InventoryLayout() {}

    /** The y of pack slot {@code i} (0 is the bottom row's left slot). */
    public static int packY(int i) {
        return PACK_Y + (PACK_ROWS - 1 - i / 9) * SLOT;
    }

    /** The y of your own inventory slot {@code slot} (9-35). */
    public static int ownY(int slot) {
        return OWN_Y + (slot - 9) / 9 * SLOT;
    }

    public static int packX(int i) {
        return LEFT + (i % 9) * SLOT;
    }

    /** The x, y of the accessory column's place {@code n}. */
    public static int columnX(int n) {
        return COLUMN_X - (n / COLUMN_SLOTS) * COLUMN_STEP;
    }

    public static int columnY(int n) {
        return COLUMN_Y + (n % COLUMN_SLOTS) * SLOT;
    }
}
