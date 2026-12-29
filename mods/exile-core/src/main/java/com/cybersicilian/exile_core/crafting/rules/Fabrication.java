package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;
import java.util.Set;

/** Metalworking and transport. Keep the ingot floor of products that melt back down.
 * The vise draws two rods per ingot from the same recipes as the rolling mill. */
final class Fabrication {
    private Fabrication() {}

    private static final Set<String> DRAWN = Set.of("iron", "copper", "gold", "brass", "bronze",
            "cast_iron", "lead", "silver", "steel", "tin", "zinc");

    private static String rod(String stock) {
        String metal = stock.replace("#c:ingots/", "").replace("minecraft:", "").replace("_ingot", "");
        return DRAWN.contains(metal) ? "#c:rods/" + metal : null;
    }

    static boolean fit(Batch b) {
        String out = b.out;
        String raw = b.material(0);
        if (b.stone) {
            // The table's one-input recipes compete with actual fabrication, even for
            // products that have no ordinary crafting recipe (Create, TFMG, DnDecor).
            if (out.endsWith("_pressure_plate")) return true;
            if (out.startsWith("createdeco:") && out.endsWith("_hull")) return true;
            if (out.endsWith("_bars")) {
                if (out.startsWith("createdeco:")) return true; // also supplied as a six-ingot grid
                return b.batch(16).pair("0N0/0 0/0N0", "000/ 0 /0 0");
            }
            if (out.endsWith("_ladder")) return b.batch(6).pair("0R0/ R / 0 ", "0 0/  0");
            if (out.endsWith("_scaffolding")) return b.batch(4).pair("0L0/R R", "0 0");
            if (out.startsWith("dndecor:large_") && out.endsWith("_chain"))
                return b.pair(" R / 0 / R ", "0 / 0");
            if (out.equals("copycats:copycat_shaft")) return b.batch(8).pair("0K0", "0 0/ K ");
            if (out.equals("create:ornate_iron_window")) return b.pair("0G/JJ", "0G");
            return false;
        }
        if (!b.shaped) return false;
        if (out.startsWith("createdeco:") && out.endsWith("_hull") && b.shape(2, 5))
            return b.fit("N0N/010/ 0 ");
        switch (out) {
            case "meadow:wooden_bucket":
                return b.fit(" C /0 0/ 1 ");
            case "botania:extrapolated_bucket":
                return b.fit(" R /010/ 0 ");
            case "meadow:wooden_cauldron":
                return b.fit("0R0/0 0/101");
            case "create:white_sail":
                return b.shape(3, 4) && b.bind("#exile_core:cordage", "100/ 2 ");
            case "create_high_seas:oar_of_boat", "create_high_seas:rudder":
                return b.bind("#exile_core:cordage", null);
            case "minecraft:bucket":
                return b.pair(" R /I I/ I ", "I I/ I ");
            case "minecraft:hopper":
                // Quark can also supply a hopper from logs alone. Keep one chest-based route.
                if (!b.shape(2, 6) || !b.has("minecraft:chest")) return true;
                return b.pair("B B/I1I/ B ", "I I/I1I/ I ");
            case "minecraft:minecart":
                return b.pair("I I/BBB/NRN", "I I/III");
            case "exile_core:cauldron":
                return b.fit("0R0/0 0/000");
            case "kaleidoscope_cookery:pot":
                return b.fit("RBR/BBB/BBB");
            case "mcwlights:golden_chain", "mcwlights:copper_chain":
                String wire = rod(raw);
                if (wire != null) return b.with(wire).fit("XX / XX/XX ");
                return false;
            case "minecraft:rail", "framedblocks:framed_fancy_rail":
                return b.fit("0J0/010/0L0");
            case "minecraft:powered_rail", "minecraft:detector_rail", "create:controller_rail",
                 "framedblocks:framed_fancy_powered_rail":
                return b.fit("0L0/010/020");
            case "minecraft:activator_rail", "framedblocks:framed_fancy_activator_rail",
                 "alexscaves:magnetic_levitation_rail":
                return b.fit("0L0/020/010");
            case "framedblocks:framed_fancy_detector_rail":
                return b.fit("010/B2B/030");
            case "astikorcartsredux:wheel":
                return b.fit("J0J/010/J0J");
        }
        if (out.endsWith("_minecart") && b.shape(2, 6) && raw.contains("iron"))
            return b.fit("1/A");
        if ((out.endsWith("_boat") || out.endsWith("_raft")) && raw.endsWith("planks")) {
            if (b.shape(1, 5)) return b.fit("SCS/0F0/000");
            if (b.shape(2, 6) && (out.endsWith("_chest_boat") || out.endsWith("_chest_raft")))
                return b.with(out.replace("_chest_boat", "_boat").replace("_chest_raft", "_raft")).fit("1/X");
        }
        if ((out.equals("minecraft:chain") || out.endsWith("_chain")) && b.shape(2, 3)
                && raw.contains("nugget")) {
            String wire = rod(b.material(1));
            return wire == null ? b.fit("0R/10") : b.with(wire).fit("0X/X0");
        }
        if (out.endsWith("_bars") && b.shape(1, 6)) {
            String wire = rod(raw);
            String power = "000/ 0 /0 0";
            return wire == null ? b.pair("0N0/0 0/0N0", power) : b.with(wire).pair("X0X/0 0/X0X", power);
        }
        return false;
    }
}
