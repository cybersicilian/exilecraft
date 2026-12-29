package com.cybersicilian.exile_core.ui.client.dusk;

/** The dusk palette (Ian, 2026-12-02): dark warm panels, one thin gold line, flat dark slots, cream text. RGB. */
public final class Dusk {
    public static final int GILT = 0xC9A45A, GILT_DIM = 0x7D6334, GILT_HI = 0xF0D58E;
    public static final int PANEL = 0x1B1510, EDGE = 0x080504, LINE = 0x8A6C37;
    public static final int SLOT = 0x0E0A08, SLOT_EDGE = 0x3B2F22, SLOT_HI = 0x2A2118;
    public static final int TEXT = 0xE8DCC0, MUTED = 0x9C8B6B, HEADING = 0xD9B76C, MARK = 0x5E4C34, ICON = 0x54452F;
    public static final int BUTTON = 0x2A2118, BUTTON_LIT = 0x4A3B29, BUTTON_DARK = 0x120D0A;
    public static final int HEALTH = 0xB8352B, MANA = 0x4F86D8, STAMINA = 0x86A84A, CALORIES = 0xD8A24A, BOSS = 0xA8322A;
    /** Timber, brass, cast iron and ceramic on a machine face. World and hand views draw from the same material. */
    public record Material(int rim, int face, int ink, int accent) {}
    public static final Material TIMBER = new Material(0x3B2A1A, 0x6B4A2B, TEXT, 0xDDA773);
    public static final Material BRASS = new Material(0x5A3D14, 0xB08440, 0x2A1C08, GILT_HI);
    public static final Material IRON = new Material(0x2B2E31, 0x5E6468, 0xF0ECE0, 0xAFCDD7);
    public static final Material CERAMIC = new Material(GILT, 0xE8E2D4, 0x3A2E5A, 0xD2C1F2);
    /** An item's rank, lowest first ({@link ItemRank}). */
    public static final int UNCOMMON = 0x8FBF6A, RARE = 0x6FA8E8, EPIC = 0xB98AE8, LEGENDARY = 0xE8A040;

    private Dusk() {}
}
