package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;

/** Glazing, textiles, binding, lighting, tableware and display fittings. */
final class Household {
    private Household() {}

    /** The two Interiors chair sets use old dye tag names. Recolour a finished chair,
     * retaining both the height and the construction cost of the original. */
    private static boolean recolourChair(Batch b) {
        if (!b.out.startsWith("interiors:") || !b.out.endsWith("_chair") || !b.shape(2, 2)) return false;
        String kind = b.out.endsWith("_floor_chair") ? "floor_chair" : "chair";
        if (b.count != 1 || !b.has("#interiors:" + kind + "s")
                || b.out.length() <= "interiors:".length() + kind.length() + 1) return false;
        String colour = b.out.substring("interiors:".length(), b.out.length() - kind.length() - 1);
        for (int i = 0; i < 2; i++) {
            if (!b.material(i).equals("#c:" + colour + "_dyes")) continue;
            b.hand = b.source.deepCopy();
            b.hand.getAsJsonArray("ingredients").set(i, ingredient("#exile_core:finishes/" + colour));
            return true;
        }
        return false;
    }

    static boolean fit(Batch b) {
        String out = b.out, stock = b.material(0);
        if (b.stone) return false;
        if (out.equals("minecraft:book") && b.has("minecraft:paper")) {
            if (b.shape(2, 4)) return b.pair("000/1C ", "000/ 1 ");
            if (b.shape(3, 6)) return b.pair("000/121/ C ", "000/121");
        }
        if (out.equals("minecraft:paper") && b.stock.size() == 1) {
            // Keep unpacking and salvage, including used scrolls. Reed and cotton
            // fibres need a screen. The Pulp Beater and Press still work directly.
            if (b.parts.size() == 3) return b.pair("000/ F ", "000");
            if (b.parts.size() == 2) return b.pair("00/ F", "00");
            if (b.parts.size() == 9) return b.fit("000/0F0/000");
        }
        if (out.equals("minecraft:bowl") && b.shape(1, 1) && stock.endsWith("_shell"))
            return b.tool(SAW); // a single trimmed shell, never a batch of four
        if (out.equals("minecraft:glass_bottle") && b.shape(1, 2))
            return b.with("#c:glass_blocks/colorless").pair("0M0/X X", "00/XX");
        if (out.endsWith("_carpet") && b.shape(1, 2)
                && (stock.endsWith("_wool") || stock.endsWith(":linen") || stock.endsWith("_fur_block")))
            return b.pair("00/ C", "00");
        if (!b.shaped) return recolourChair(b);
        if (out.endsWith("_pane") && b.shape(1, 6)) return b.tool(CHISEL);
        if (out.equals("framedblocks:framed_pane")) return b.tool(CHISEL);
        if (out.equals("mcwwindows:window_base")) return b.pair("J0J/GFG/J0J", "000/010/000");
        if ((out.endsWith("_window") || out.endsWith("_glass_pane")) && b.stock.size() == 2) {
            // A plank surrounded by eight full glass blocks. Split the hand batch to leave
            // space for the frame and seal. Power keeps the original eight blocks for eight windows.
            if (out.endsWith("_window") && b.quantities(8, 1) && b.count == 8
                    && (stock.equals("minecraft:glass") || stock.equals("#c:glass_blocks/colorless"))
                    && b.material(1).endsWith("_planks"))
                return b.with("#exile_core:seals").batch(4).fit("0F0/ 1 /0X0");
            if (b.parts.size() == 4 && b.material(1).contains("glass_blocks")) {
                // Window panes wash back to clear panes. Each pair of windows needs
                // two blocks of glass even when the driven crafter makes the joints.
                return b.with("#exile_core:seals").pair(" X /010/ 10", "010/ 1 ");
            }
            // An eight-pane dye or trim is already paid stock. Substituting two panes for fittings
            // here would give free glass on washing. Only fit new windows, retaining all glazing.
            if (out.endsWith("_window") && b.parts.size() == 9 && stock.endsWith("planks")) {
                if (b.material(1).contains("glass_blocks") && java.util.Collections.frequency(b.parts, b.stock.get(1)) == 4)
                    return b.with("#exile_core:seals").fit("101/0F0/1X1");
                if (b.material(1).endsWith("glass_pane") && b.count == 16)
                    return b.with("#exile_core:seals").batch(4).pair("101/0F0/1X1", "101/0 0/101");
            }
            if (stock.endsWith("_seaglass_fragments")) return b.fit(" 0 /010/J0J");
        }
        if (out.endsWith("_banner") && stock.endsWith("_wool") && b.shape(3, 8))
            return b.fit("000/000/12C");
        if (out.endsWith("_sign") && b.stock.size() == 2) {
            if (b.shape(2, 8) && b.material(1).contains("chain")) return b.fit("1J1/000/000");
            if (b.shape(2, 7)) return b.fit("000/000/J1J");
        }
        if ((out.equals("minecraft:bookshelf") || out.endsWith("_bookshelf")) && b.parts.size() == 9) {
            if (b.stock.size() == 2) {
                if (out.startsWith("everycomp:q/") && stock.endsWith("_planks") && b.has("minecraft:book"))
                    return b.pair("F00/111/J00", "010/010/010");
                if (stock.equals("#minecraft:planks")) return b.pair("F00/111/00J", "00 /111/ 00");
                return b.fit("0J0/111/0F0");
            }
            if (b.stock.size() == 3 && b.has("minecraft:bookshelf")) return b.fit("0J0/121/0F0");
        }
        if (out.startsWith("exile_core:") && out.endsWith("_lantern") && b.shape(3, 9)
                && b.material(1).contains("glass_panes")) return b.pair("000/121/000", " 0 /121/000");
        if (out.endsWith("_lantern") && b.shape(2, 9) && b.material(1).endsWith("torch"))
            return b.fit("000/G1G/000");
        // Macaw's silhouettes distinguish the variants. Hang all of them from a
        // glazed lantern, with the same outline in nuggets as the original cage.
        if (out.startsWith("mcwlights:") && out.endsWith("_lantern") && b.has("minecraft:torch")) {
            b.hand = b.source.deepCopy();
            for (var e : b.hand.getAsJsonObject("key").entrySet())
                if (id(e.getValue()).equals("minecraft:torch")) e.setValue(ingredient("minecraft:lantern"));
            return b.power(null);
        }
        return switch (out) {
            case "minecraft:painting", "minecraft:item_frame", "framedblocks:framed_item_frame" ->
                    b.shape(2, 9) && b.fit("0J0/F1F/0C0");
            // A single wick in wax is already a candle. A dipping line cuts three wicks from one length.
            case "minecraft:candle" -> b.shape(2, 2) && b.count == 1
                    && (stock.equals("#c:strings") || stock.equals("minecraft:string"))
                    && b.fit("C/1") && b.batch(3).power(" 0 /111");
            case "legendary_monsters:soul_candle" -> b.fit(" 0 /C1C/ 2 ");
            case "minecraft:lantern", "minecraft:soul_lantern" -> b.shape(3, 9) && b.pair("000/121/000", " 0 /121/000");
            case "minecraft:glass_bottle" -> b.shape(1, 3) && b.fit("0M0/ 0 ");
            case "minecraft:flower_pot", "framedblocks:framed_flower_pot",
                 "handcrafted:terracotta_bowl" -> b.shape(1, 3) && b.fit("0M0/ 0 ");
            case "handcrafted:terracotta_medium_pot", "handcrafted:terracotta_thin_pot" -> b.tool(CHISEL);
            case "minecraft:bowl" -> b.shape(1, 3) && b.fit("0J0/ 0 ");
            case "handcrafted:wood_bowl", "farm_and_charm:pet_bowl" -> b.bind(PEG, null);
            case "farm_and_charm:bowl", "meadow:fondue_pot" -> b.bind("#c:rods/iron", null);
            case "farmersdelight:canvas_sign" -> b.fit("010/010/J2J");
            case "farmersdelight:hanging_canvas_sign" -> b.fit("2J2/010/010");
            case "candlelight:table_sign", "bakery:street_sign" -> b.bind(PEG, null);
            default -> false;
        };
    }
}
