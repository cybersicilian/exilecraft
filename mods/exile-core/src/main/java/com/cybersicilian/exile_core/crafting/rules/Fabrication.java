package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;
import java.util.Set;

/** Metalworking and transport. Keep the ingot floor of products that melt back down.
 * The vise draws two rods per ingot from the same recipes as the rolling mill. */
final class Fabrication {
    private Fabrication() {}

    private static final Set<String> DRAWN = Set.of("iron", "copper", "gold", "brass", "bronze",
            "cast_iron", "lead", "silver", "steel", "tin", "zinc", "electrum", "aluminum", "netherite");

    private static String rod(String stock) {
        // Recipes can still carry Create Deco's old name before Almost Unified
        // folds industrial ingots and sheets into cast iron. Its block is distinct.
        String metal = switch (stock) {
            case "tfmg:cast_iron_ingot", "createbigcannons:cast_iron_ingot",
                 "createdeco:industrial_iron_ingot", "#c:ingots/industrial_iron",
                 "#c:plates/industrial_iron" -> "cast_iron";
            default -> stock.replace("#c:ingots/", "").replace("#c:plates/", "")
                    .replace("minecraft:", "").replace("_ingot", "");
        };
        return DRAWN.contains(metal) ? "#c:rods/" + metal : null;
    }

    private static boolean woodenChest(Batch b) {
        // NeoForge accepts wooden chests except trapped ones. Keep its full
        // ingredient in both recipes, including the exclusion and modded woods.
        var chest = b.stock.get(1);
        if (chest instanceof com.google.gson.JsonObject o
                && FittedRecipes.text(o.get("type")).equals("neoforge:difference")) chest = o.get("base");
        String input = FittedRecipes.id(chest);
        return input.equals("minecraft:chest") || input.equals("#c:chests/wooden");
    }

    static boolean fit(Batch b) {
        String out = b.out;
        String raw = b.material(0);
        if (b.stone) {
            // The table's one-input recipes compete with actual fabrication, even for
            // products that have no ordinary crafting recipe (Create, TFMG, DnDecor).
            if (out.endsWith("_pressure_plate")) return true;
            if (out.startsWith("createdeco:") && out.endsWith("_hull")) return true;
            String stockRod = rod(raw);
            // Almost Unified makes Create Deco's industrial iron and TFMG's cast iron the same stock.
            // Fit the same rods and ingots. Their positions select the finish, even after mirroring.
            if ("#c:rods/cast_iron".equals(stockRod)) {
                if (out.equals("tfmg:cast_iron_bars"))
                    return b.with(stockRod).batch(16).pair("0X0/X X/0X0", "00 /0 0/ 00");
                if (out.equals("tfmg:cast_iron_ladder"))
                    return b.with(stockRod).batch(6).pair("0 0/X0X", "0 / 0/0 ");
            }
            if (out.endsWith("_bars")) {
                if (out.startsWith("createdeco:")) return true; // also supplied as a six-ingot grid
                if (stockRod != null) return b.with(stockRod).batch(16).pair("X0X/0 0/X0X", "000/ 0 /0 0");
                return b.batch(16).pair("0N0/0 0/0N0", "000/ 0 /0 0");
            }
            // Use iron supports only for stock without its own workable rod.
            String support = stockRod == null ? "#c:rods/iron" : stockRod;
            if (out.endsWith("_ladder")) return b.with(support).batch(6).pair("0X0/ X / 0 ", "0 0/  0");
            if (out.endsWith("_scaffolding")) return b.with(support).batch(4).pair("0L0/X X", "0 0");
            if (out.startsWith("dndecor:large_") && out.endsWith("_chain"))
                return b.with(support).pair(" X / 0 / X ", "0 / 0");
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
            case "create_high_seas:rudder":
                return b.shape(2, 2) && b.with("#exile_core:seals").fit("0X/C1");
            case "create_high_seas:oar_of_boat":
                return b.bind("#exile_core:cordage", null);
            case "minecraft:bucket":
                return b.pair(" R /I I/ I ", "I I/ I ");
            case "minecraft:hopper":
                // Quark can also supply a hopper from logs alone. Keep one chest-based route.
                if (!b.shape(2, 6) || !woodenChest(b)) return true;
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
            // A pegged skiff needs no resin industry. A boatyard can caulk the same frame with pitch.
            if (b.shape(1, 5)) return b.fit("DCT/0F0/000");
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
