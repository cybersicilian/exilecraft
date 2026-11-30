package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.factory.FactoryLayout.Size;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;

/**
 * What a factory building's definition says about its inside, from the {@code "factory"} section of its
 * {@code properties}:
 * <pre>"factory": {
 *   "interior": [32, 12, 32],   // the room's width, height and depth in blocks (default 32 x 12 x 32)
 *   "door_key": "D",            // the pattern key of the two doorway cells in the front wall (default "D")
 *   "port_addon": "port"        // the addon kind whose blocks are ports (default "port")
 * }</pre>
 * Any building of any shape may be a factory: the room's size is data, and ports pair by where they sit in the shell.
 */
record FactoryConfig(Size interior, char doorKey, String portAddon) {
    static final Size DEFAULT_INTERIOR = new Size(32, 12, 32);

    static FactoryConfig of(MultiblockDefinition def) {
        JsonObject s = def.section("factory");
        Size size = DEFAULT_INTERIOR;
        if (s.has("interior")) {
            JsonArray a = GsonHelper.getAsJsonArray(s, "interior");
            size = new Size(clamp(a.get(0).getAsInt(), 3, 128), clamp(a.get(1).getAsInt(), 3, 64), clamp(a.get(2).getAsInt(), 3, 128));
        }
        String door = GsonHelper.getAsString(s, "door_key", "D");
        return new FactoryConfig(size, door.charAt(0), GsonHelper.getAsString(s, "port_addon", "port"));
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
