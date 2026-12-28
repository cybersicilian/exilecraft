package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.storage.StockpileSizeTable;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.GsonHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the storehouse definition says about storage, from the {@code "storehouse"} section of its
 * {@code properties}:
 * <pre>"storehouse": {
 *   "interior_key": "I",                  // the pattern key whose cells are the stockpile (default "I")
 *   "per_cell": 16,                       // blocks of one kind a cell holds (default: a stockpile's per_cell)
 *   "per_cell_per_addon": { "rack": 2 }   // added to per_cell for each counted addon of that kind
 * }</pre>
 * The interior's footprint and height come from the structure; nothing about size or density is in code.
 */
record StorehouseConfig(char interiorKey, int basePerCell, Map<String, Integer> perAddon) {
    static StorehouseConfig of(MultiblockDefinition def) {
        JsonObject s = def.section("storehouse");
        String key = GsonHelper.getAsString(s, "interior_key", "I");
        Map<String, Integer> per = new LinkedHashMap<>();
        if (s.has("per_cell_per_addon")) GsonHelper.getAsJsonObject(s, "per_cell_per_addon").entrySet().forEach(e -> per.put(e.getKey(), e.getValue().getAsInt()));
        return new StorehouseConfig(key.charAt(0), Math.max(1, GsonHelper.getAsInt(s, "per_cell", StockpileSizeTable.INSTANCE.perCell())), per);
    }

    /** Missing or malformed order data disables the bay without disabling the store. */
    static int orderLimit(MultiblockDefinition def, BlockState above) {
        var section = def.section("storehouse");
        if (above.isAir() || !GsonHelper.isObjectNode(section, "order_bay")) return 0;
        var bay = section.getAsJsonObject("order_bay");
        if (!GsonHelper.isStringValue(bay, "rack") || !GsonHelper.isNumberValue(bay, "limit")) return 0;
        var rack = ResourceLocation.tryParse(GsonHelper.getAsString(bay, "rack"));
        return BuiltInRegistries.BLOCK.getKey(above.getBlock()).equals(rack)
                ? Math.clamp(GsonHelper.getAsInt(bay, "limit"), 0, 64) : 0;
    }

    /** Blocks of one kind a cell holds with these addon counts. */
    int perCell(Map<String, Integer> addons) {
        int n = basePerCell;
        for (Map.Entry<String, Integer> a : addons.entrySet()) n += a.getValue() * perAddon.getOrDefault(a.getKey(), 0);
        return Math.max(1, n);
    }
}
