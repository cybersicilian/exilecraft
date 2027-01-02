package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Finishing operations on existing parts. Keep the source material, conditions and result components. */
final class Assembly {
    private static final String FASTENERS = "#exile_core:fasteners";
    private static final String CORD = "#exile_core:cordage";
    private static final Pattern FURNITURE = Pattern.compile(
            ".*(?:_|:)(?:chair|stool|bench|couch|sofa|armchair|table|desk|shelf|shelves|cabinet|cupboard"
                    + "|dresser|wardrobe|counter|drawer|drawers|nightstand|seat|shutter|shutters|support|window_casing)$");

    private static final Pattern DINING = Pattern.compile(
            "kaleidoscope_cookery:(?:kalc/[^/]+/)?(?:chair|cook_stool|table)_.+");

    private Assembly() {}

    static boolean fit(Batch b, Predicate<String> present) {
        if (b.stone) return false;
        String out = b.out;
        // The retired hemp is not an insulator. Hand wrap each coil and bind the batch,
        // or share a roll of canvas across each pair on a powered winding line.
        if (b.shaped && b.quantities(5, 4) && b.count == 4 && b.material(0).equals("#c:fabric_hemp")
                && out.startsWith("immersiveengineering:wirecoil_") && out.equals(b.material(1) + "_ins")
                && present.test("farmersdelight:canvas"))
            return b.with("farmersdelight:canvas").pair("X1X/1X1/X1X", "1X1/1X1");
        // Quark and Woodworks both install ladders and shelves for some of the same woods.
        // Turn the Quark assembly on both grids. Keep every rung and book.
        if (out.startsWith("everycomp:q/") && b.shaped && b.material(1).endsWith("_planks")
                && out.endsWith("_ladder") && b.shape(2, 7) && b.has("minecraft:stick"))
            return b.pair("000/C1C/000", "000/ 1 /000");
        if (!b.shaped && b.shape(2, 2) && (out.endsWith("_chest_boat") || out.endsWith("_chest_raft"))) {
            // A chest and one plank cannot substitute for an entire boat. Leave the provider's chest
            // predicate, order, conditions and output intact. Never introduce an absent add-on hull.
            String hull = out.replace("_chest_boat", "_boat").replace("_chest_raft", "_raft");
            if (!present.test(hull)) return false;
            for (int slot = 0; slot < 2; slot++) {
                String other = b.material(1 - slot);
                if (!other.equals("#c:chests/wooden") && !other.equals("minecraft:chest")) continue;
                if (!b.material(slot).endsWith("planks")) continue;
                b.hand = b.source.deepCopy();
                b.hand.getAsJsonArray("ingredients").set(slot, ingredient(hull));
                return true;
            }
        }
        if ((FURNITURE.matcher(out).matches() || DINING.matcher(out).matches()) && furniture(b)) return true;
        if (!b.shaped) {
            if (out.equals("create:desk_bell") && b.shape(2, 2) && b.has("create:andesite_casing"))
                return b.bind(present.test("exile_core:copper_spring") ? "#c:springs/copper" : "#c:wires/copper", "01");
            if (out.equals("railways:conductor_whistle") && b.shape(2, 2) && b.has("#c:nuggets/brass"))
                return b.bind(reed(present), "0/1");
            return false;
        }
        if (fixtures(b, present)) return true;
        // The crusher refunds up to eight chips for a plank or four for a slab. Four per board
        // would more than pay for another composter. A powered press loses no chips.
        if (out.equals("createdieselgenerators:chip_wood_block") && b.shape(1, 4)
                && b.material(0).equals("createdieselgenerators:wood_chip"))
            return b.pair("000/000/000", "000/0 0/000");
        if (out.startsWith("mcwdoors:") && out.endsWith("_door") && b.parts.size() == 6
                && b.has("minecraft:iron_ingot") && b.stock.stream().noneMatch(i -> id(i).endsWith("_door"))) {
            // The machine can form the pivots in place, but the powered panel still needs its control.
            String joint = metalFastener(present.test("satiscraftory:screws"));
            b.hand = DecorativeJoinery.fasten(b.source, 1, joint, "minecraft:lever", joint);
            b.machine = DecorativeJoinery.fasten(b.source, 1, "minecraft:lever");
            if (b.hand == null || b.machine == null) return false;
            mechanical(b.machine);
            return true;
        }
        // Powered shears align the slats. By hand, string them between paired rails.
        if (out.endsWith("_blinds") && b.shape(2, 9) && b.material(0).equals("minecraft:stick")
                && b.material(1).endsWith("_slab")) return b.fit("111/0C0/0C0");
        if (out.endsWith("_ranch_trapdoor") && b.shape(2, 9) && b.material(0).equals("minecraft:stick")
                && b.material(1).endsWith("_log")) return b.with(HINGE).batch(1).fit("X1X/0F0/1 1");
        if (out.endsWith("_ceiling_fan_light") && b.shape(4, 5) && b.has("minecraft:glowstone_dust")
                && b.has("minecraft:iron_ingot")) return fasten(b, "#c:wires/copper");
        if (out.endsWith("_roof") && b.stock.size() == 2 && timber(b.material(0))
                && (b.has("minecraft:stick") || b.has("minecraft:glass")))
            return fasten(b, b.has("minecraft:glass") ? "#exile_core:seals" : FASTENERS);
        // Keep the banner clear of the Supplementaries flag when the crafter checks the bench first.
        if (out.endsWith("_banner") && b.quantities(6, 1) && b.material(0).endsWith("_wool")
                && b.material(1).endsWith(":stick")) return b.pair("000/000/1CN", "000/010/ 0 ");
        if (out.startsWith("createdeco:") && out.endsWith("_lamp") && b.shape(3, 3)
                && b.material(2).startsWith("#c:plates/")) return b.fit(" 0 /G1G/ 2 ");
        if (out.endsWith("_pressure_plate") && b.shape(1, 2) && b.material(0).endsWith("planks"))
            return b.fit("00/JC");
        if (out.endsWith("_chest") && b.shape(2, 8) && b.material(0).endsWith("planks")
                && b.has("#c:rods/copper")) return fasten(b, HINGE);
        if (out.equals("create:redstone_contact") && b.shape(3, 7) && b.has("#c:plates/iron")
                && b.has("#c:dusts/redstone") && b.material(0).equals("minecraft:cobblestone")) {
            // The crafter seats the dust directly against the plate. The hand contact needs a conductor.
            return b.with("#c:wires/copper").fit("X1 /020/000");
        }
        if (out.endsWith("_door") && b.shape(5, 9) && b.has(HINGE) && b.has(FRAME)
                && b.has(PEG) && b.material(0).endsWith("_planks") && b.count == 1) {
            // Only the plain planked door from ShelterUpgrades. Keep sliding doors, inlays and ironwork distinct.
            b.hand = b.source;
            return b.batch(2).power("00/00/00");
        }
        return false;
    }

    private static String reed(Predicate<String> present) {
        return present.test("exile_core:brass_foil") ? "#c:foils/brass" : "#c:plates/brass";
    }

    private static boolean fixtures(Batch b, Predicate<String> present) {
        String out = b.out, raw = b.material(0);
        // The deduplicated three-log column makes twelve shafts (#2231). Keep both the column and
        // the yield, using a locating peg as on the two-stem and bamboo versions.
        if (out.startsWith("createcasing:") && out.endsWith("_shaft") && b.shape(1, 3)
                && raw.endsWith("_log")) return b.fit("0 /0J/0 ");
        if (out.startsWith("aeronautics:") && out.endsWith("_envelope") && b.shape(2, 4)
                && raw.endsWith("_wool") && b.has("minecraft:stick")) return b.fit("01/10/ C");
        if ((out.equals("create:peculiar_bell") || out.equals("alloyed:bronze_bell"))
                && b.shape(2, 2) && raw.startsWith("#c:storage_blocks/"))
            return b.with(raw.replace("storage_blocks/", "rods/")).fit("0/1/X");
        return switch (out) {
            case "create_high_seas:buoy" -> b.shape(2, 8) && raw.endsWith("_wool") && b.fit("010/1C1/010");
            case "farm_and_charm:water_sprinkler" -> b.shape(3, 9) && raw.endsWith("planks")
                    && b.has("#farm_and_charm:water_bottles") && b.fit("101/RFR/020");
            case "candlelight:dinner_bell" -> b.shape(2, 7) && raw.endsWith("iron_nugget") && b.fit("R0 /000/111");
            case "create_things_and_misc:portable_whistle" -> b.shape(3, 4) && b.has("#c:plates/gold")
                    && b.bind(reed(present), null);
            case "meadow:oil_lantern" -> b.shape(3, 7) && b.has("minecraft:torch")
                    && b.pair("G0G/020/111", " 0 /G2G/111");
            case "bellsandwhistles:headlight" -> b.shape(2, 4) && b.has("minecraft:torch")
                    && b.pair("0G/01/0G", "0 /01/0G");
            case "mcwlights:lava_lamp" -> b.shape(3, 5) && b.has("minecraft:lava_bucket")
                    && b.pair("G0G/010/ 2 ", " 0 /G1G/ 2 ");
            case "candlelight:lamp" -> b.shape(3, 7) && b.has("minecraft:torch")
                    && b.pair("121/G0G/000", "121/ 0G/000");
            // Firedamp safety depends on the original gauze. This lamp needs a wick, not a glass globe.
            case "exile_core:davy_lamp" -> b.shape(3, 5) && b.has("minecraft:iron_bars")
                    && b.fit(" 0 /010/C2 ");
            default -> false;
        };
    }

    private static boolean timber(String material) {
        return material.endsWith("planks") || material.endsWith("_slab") || material.endsWith("wooden_slabs")
                || material.endsWith("_log") || material.endsWith("_stem") || material.endsWith("_wood");
    }

    /** Only fresh framing. Repainting, adding a cushion or mounting an already assembled seat keeps its recipe. */
    private static boolean furniture(Batch b) {
        if (b.parts.size() >= 9 || b.parts.size() < 2 || b.has(PEG) || b.has(HINGE) || b.has(FRAME)
                || b.has(CORD) || b.has(FASTENERS)) return false;
        boolean wood = false, upholstery = false;
        for (var part : b.stock) {
            String material = id(part);
            if (FURNITURE.matcher(material).matches() || material.endsWith("_trapdoor")
                    || material.contains("dyes/") || material.endsWith("_dye")) return false;
            wood |= timber(material);
            upholstery |= material.endsWith("wool") || material.endsWith("carpet") || material.endsWith("cushions");
        }
        if (!wood) return false;
        if (!b.shaped) {
            if (!upholstery) return false;
            if (b.shape(2, 2)) return b.bind(CORD, "0/1");
            if (b.shape(3, 3)) return b.bind(CORD, "012");
            if (b.shape(2, 3)) return b.bind(CORD, "00/ 1");
            return false;
        }
        // The stool has a solid top, the table a T. Lay the bench across the middle of the powered grid.
        if (b.out.equals("brewery:bench") && b.shape(1, 5) && b.material(0).equals("#minecraft:planks"))
            return b.with(FASTENERS).pair("000/ X /0 0", " 0 /000/ 0 ");
        // Skyroot is also a Quark wooden slab. Splay the feet to keep any wool colour usable.
        if (b.out.equals("ascended_quark:skyroot_stool") && b.quantities(3, 3)
                && b.material(0).equals("#minecraft:wool") && b.material(1).equals("aether:skyroot_slab"))
            return b.pair("000/1C1/ 1 ", "000/1 1/ 1 ");
        if (b.out.endsWith("shutter") || b.out.endsWith("shutters")) return fasten(b, HINGE);
        return fasten(b, upholstery ? CORD : FASTENERS);
    }

    // The crafter tries bench recipes first. Avoid the sawhorse, sideboard and breadbox
    // even when their tags accept every wood. Other bills keep the provider's layout.
    private static String poweredLayout(Batch b) {
        // A straight column of three slabs makes Quark vertical slabs in the same species.
        if (b.out.endsWith("_louvered_shutter") && b.shape(1, 3) && b.material(0).endsWith("_slab"))
            return "0 / 0/0 ";
        if ((b.out.endsWith("_desk") || b.out.endsWith("_table")) && b.quantities(4, 3)
                && b.material(0).equals("minecraft:stick") && b.material(1).endsWith("_planks"))
            return "111/000/ 0 ";
        if (b.out.endsWith("_nightstand") && b.quantities(5, 1) && b.material(0).endsWith("_planks")
                && b.material(1).equals("#handcrafted:chests")) return "000/ 1 /0 0";
        if (b.out.endsWith("_window_casing") && b.quantities(5, 3)
                && b.material(0).equals("minecraft:stick") && b.material(1).endsWith("_slab"))
            return "111/0 0/000";
        return null;
    }

    /** Reuse the decorative joinery fitter. Keep a full layout intact and never replace a defining insert. */
    private static boolean fasten(Batch b, String part) {
        if (!b.source.get("result").isJsonObject()) return false;
        b.hand = DecorativeJoinery.fasten(b.source, b.count, part);
        return b.hand != null && b.power(poweredLayout(b));
    }
}
