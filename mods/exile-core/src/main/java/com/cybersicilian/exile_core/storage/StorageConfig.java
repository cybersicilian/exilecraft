package com.cybersicilian.exile_core.storage;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-storage.toml}: switches for the storage rules (design bible: Storage, Inventory). */
public final class StorageConfig {
    /** Opt in on both sides of a Nightly .11 world. */
    public static final boolean STORAGE_11 = Boolean.getBoolean("exile.storage11");
    private static final ModConfigSpec.BooleanValue ITEMS_ONLY;
    private static final ModConfigSpec.BooleanValue INVENTORY_LOCK;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("storage");
        ITEMS_ONLY = b.comment("Chests, barrels, baskets, crates and every block in #exile_core:items_only refuse placeable",
                        "blocks (BlockItems), except items in #exile_core:storable_blocks. Blocks go in stockpiles.")
                .define("items_only_containers", true);
        INVENTORY_LOCK = b.comment("Lock the player's main-inventory rows that are not open yet (Act 0: hotbar plus one row).",
                        "Open rows are kept per player; /exile inventory rows <n> sets them.")
                .define("inventory_rows_locked", true);
        b.pop();
        SPEC = b.build();
    }

    private StorageConfig() {}

    /** True until the config file has loaded, so the rules hold from the first tick. */
    public static boolean itemsOnly() { return get(ITEMS_ONLY); }

    public static boolean inventoryLock() { return get(INVENTORY_LOCK); }

    private static boolean get(ModConfigSpec.BooleanValue v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }
}
