package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile.rules.multiblock.AddonKind;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/**
 * A structure loaded from {@code data/<ns>/exile/multiblocks/<name>.json}, id {@code <ns>:<name>} (Exile Core's
 * multiblock framework, #16). The file:
 * <pre>{
 *   "controller": "C",                       // the character that stands for the controller block (default "C")
 *   "layers": [                              // bottom layer first; each layer's rows run back (north) to front (south)
 *     [ "FFF", "FFF" ],                      // the pattern is written with its front to the south and matches
 *     [ "WWW", "WCW" ]                       // in all four rotations; a space is a cell nobody cares about
 *   ],
 *   "keys": {                                // what may fill each character: one matcher or a list of alternatives
 *     "F": ["#minecraft:planks", "minecraft:stone_bricks"],   // "#tag", "namespace:block", "air" or "any"
 *     "W": "#minecraft:logs"
 *   },
 *   "addon_slots": ["W"],                    // keys whose cells may hold an addon block instead (optional)
 *   "addons": {                              // upgrade blocks counted in those slots (optional)
 *     "rack": { "blocks": "exile_core:storehouse_rack", "max": 8 }   // "max" omitted: no cap
 *   },
 *   "act": 0,                                // first act in the journal, defaults to the upgrade grade
 *   "recheck_ticks": 100,                    // how often a controller re-reads its shape (optional)
 *   "upgrades": { "slots": 4, "act": 1 },    // machine upgrades (optional; every structure takes them): base slots,
 *                                            // and the core grade when no core block stands in the frame
 *   "properties": { }                        // anything the controller itself reads, e.g. the storehouse's "storehouse" block
 * }</pre>
 * Controllers (subclasses of {@link MultiblockControllerBlockEntity}) name their definition by id; other mods add
 * structures with data alone.
 */
public record MultiblockDefinition(ResourceLocation id, MultiblockPattern pattern, int recheckTicks, JsonObject properties,
                                   UpgradeSpec upgrades, int act) {
    public static final int DEFAULT_RECHECK_TICKS = 100;

    /**
     * How a structure takes machine upgrades (Ian, 2026-12-05: every multiblock does, on Oritech's model; docs/plans/
     * multiblock-upgrades.md): {@code slots} base slots against its outside, and {@code act}, the core grade it has
     * when no core block from the upgrade table stands in its frame.
     */
    public record UpgradeSpec(int slots, int act) {
        public static final UpgradeSpec DEFAULT = new UpgradeSpec(4, 1);

        static UpgradeSpec parse(JsonObject root) {
            if (!root.has("upgrades")) return DEFAULT;
            JsonObject o = GsonHelper.getAsJsonObject(root, "upgrades");
            return new UpgradeSpec(Math.max(0, GsonHelper.getAsInt(o, "slots", DEFAULT.slots())),
                    Math.max(0, Math.min(10, GsonHelper.getAsInt(o, "act", DEFAULT.act()))));
        }
    }

    public MultiblockDefinition(ResourceLocation id, MultiblockPattern pattern, int recheckTicks, JsonObject properties) {
        this(id, pattern, recheckTicks, properties, UpgradeSpec.DEFAULT);
    }

    public MultiblockDefinition(ResourceLocation id, MultiblockPattern pattern, int recheckTicks, JsonObject properties,
                                  UpgradeSpec upgrades) {
        this(id, pattern, recheckTicks, properties, upgrades, upgrades.act());
    }

    /** How far (in blocks, any axis) any rotation of the pattern reaches from the controller. */
    public int reach() {
        int r = 0;
        for (int rot = 0; rot < 4; rot++) {
            MultiblockPattern.Bounds b = pattern.bounds(rot);
            r = Math.max(r, Math.max(Math.max(Math.abs(b.minX()), Math.abs(b.maxX())), Math.max(Math.abs(b.minY()), Math.abs(b.maxY()))));
            r = Math.max(r, Math.max(Math.abs(b.minZ()), Math.abs(b.maxZ())));
        }
        return r;
    }

    /** A named section of {@code properties}, or an empty object. */
    public JsonObject section(String name) {
        return properties.has(name) && properties.get(name).isJsonObject() ? properties.getAsJsonObject(name) : new JsonObject();
    }

    /** Reads one definition file; throws {@link RuntimeException} (an illegal argument or JSON error) when it is malformed. */
    public static MultiblockDefinition parse(ResourceLocation id, JsonObject root) {
        String controller = GsonHelper.getAsString(root, "controller", "C");
        if (controller.length() != 1) throw new IllegalArgumentException("\"controller\" must be one character");

        List<List<String>> layers = new ArrayList<>();
        for (JsonElement layer : GsonHelper.getAsJsonArray(root, "layers")) {
            List<String> rows = new ArrayList<>();
            for (JsonElement row : layer.getAsJsonArray()) rows.add(row.getAsString());
            layers.add(rows);
        }

        Map<Character, List<BlockMatcher>> keys = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "keys").entrySet()) {
            if (e.getKey().length() != 1) throw new IllegalArgumentException("key \"" + e.getKey() + "\" must be one character");
            keys.put(e.getKey().charAt(0), matchers(e.getValue()));
        }

        Set<Character> slots = new LinkedHashSet<>();
        if (root.has("addon_slots")) for (JsonElement e : GsonHelper.getAsJsonArray(root, "addon_slots")) slots.add(e.getAsString().charAt(0));

        List<AddonKind> addons = new ArrayList<>();
        if (root.has("addons")) {
            for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "addons").entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                addons.add(new AddonKind(e.getKey(), matchers(o.get("blocks")), GsonHelper.getAsInt(o, "max", Integer.MAX_VALUE)));
            }
        }

        int recheck = Math.max(1, GsonHelper.getAsInt(root, "recheck_ticks", DEFAULT_RECHECK_TICKS));
        JsonObject props = root.has("properties") ? GsonHelper.getAsJsonObject(root, "properties") : new JsonObject();
        UpgradeSpec upgrades = UpgradeSpec.parse(root);
        return new MultiblockDefinition(id, new MultiblockPattern(layers, controller.charAt(0), keys, slots, addons), recheck, props,
                upgrades, GsonHelper.getAsInt(root, "act", upgrades.act()));
    }

    private static List<BlockMatcher> matchers(JsonElement e) {
        if (e == null) throw new IllegalArgumentException("missing block matcher");
        List<BlockMatcher> out = new ArrayList<>();
        if (e.isJsonArray()) for (JsonElement m : (JsonArray) e) out.add(BlockMatcher.parse(m.getAsString()));
        else out.add(BlockMatcher.parse(e.getAsString()));
        return out;
    }
}
