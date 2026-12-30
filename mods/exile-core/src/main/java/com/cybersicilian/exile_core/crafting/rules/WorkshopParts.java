package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;

/** Rigging, farm equipment, controls, drive parts and instruments. */
final class WorkshopParts {
    private WorkshopParts() {}

    static boolean fit(Batch b) {
        if (b.stone) return false;
        String out = b.out, raw = b.material(0);
        if (!b.shaped) {
            if (out.equals("petrolsparts:shaft_half") && b.shape(1, 1))
                return b.pair("0/J", "0"); // also cut from a full shaft
            if (b.has("create:shaft") && b.stock.size() == 2
                    && (out.startsWith("gnkinetics:") || out.startsWith("dndecor:"))
                    && (out.endsWith("cogwheel") || out.endsWith("_gear"))) {
                String fitting = out.endsWith("_gear") ? "#c:nuggets/iron" : PEG;
                return switch (b.parts.size()) {
                    case 2 -> b.bind(fitting, "01");
                    case 3 -> b.bind(fitting, "010");
                    case 4 -> b.bind(fitting, "000/ 1 ");
                    default -> false;
                };
            }
            if (out.endsWith("cogwheel") && (b.has("create:shaft") || b.has("create:cogwheel"))
                    && b.has("#minecraft:planks"))
                return b.bind(PEG, null); // Create already supplies deploying
            return false;
        }
        // A fitted hub or a screwed joint takes a hand tool. A driven crafter
        // seats it directly, retaining the original parts and batch size.
        if (out.startsWith("exile_core:") && out.endsWith("_gear") && b.shape(2, 5)
                && raw.startsWith("#c:plates/") && b.material(1).startsWith("#c:rods/"))
            return b.tool("#exile_core:tools/soft_mallets");
        if (b.has("#c:screws") && (out.equals("create:metal_bracket")
                || out.equals("create:chute") || out.equals("create_connected:brass_chute")))
            return b.tool("#exile_core:tools/screwdrivers");
        if (out.endsWith("_pressure_plate")) {
            if (b.shape(1, 2)) return b.fit("00/JN");
            if (b.shape(2, 4)) return b.fit("00/11/JN");
        }
        if (out.endsWith("_ladder") || out.equals("minecraft:ladder")) {
            if (b.shape(1, 7)) return b.fit("0C0/000/0C0");
            if (b.shape(2, 7) && b.material(1).endsWith("planks")) return b.fit("0C0/010/0C0");
            if (b.shape(2, 7)) return b.fit("0M0/0M0/111");
        }
        if (out.startsWith("createcasing:") && out.endsWith("_shaft") && b.shape(1, 2))
            return b.pair("0/J/0", "0 / 0");
        if (out.startsWith("immersive_melodies:")) return instrument(b);
        return switch (out) {
            // Twisty Twig is string. The frame uses the same poles with its tie at the top.
            case "minecraft:scaffolding" -> b.bind(PEG, b.quantities(6, 1)
                    && (raw.equals("#c:rods/wooden") || raw.equals("minecraft:stick")) ? "0 0/010/0 0" : null);
            case "alexscaves:metal_scaffolding" -> b.bind(PEG, null);
            case "minecraft:lead" -> b.bind(HINGE, null);
            case "supplementaries:rope" -> b.with("exile_tinkers:cordage").fit("0/X/0");
            case "minecraft:composter" -> b.fit("0J0/0F0/000");
            // Landfall's starter basket already binds sticks with cord. Keep both routes 2x2.
            case "exile_core:basket" -> b.shape(1, 4) && b.fit("0C/00");
            case "farm_and_charm:water_trough" -> b.bind(FRAME, null);
            case "farmersdelight:wooden_basket", "farmersdelight:bamboo_basket",
                 "dustydecorations:wicker_basket", "kaleidoscope_cookery:fruit_basket",
                 "minersdelight:sticky_basket", "trailandtales_delight:bamboo_basket" ->
                    b.bind("#exile_core:cordage", null);
            case "wok_and_bowl:rattan_basket" -> b.fit("0C0/010/000");
            case "minecraft:lever", "create:analog_lever", "framedblocks:framed_lever" ->
                    b.shape(2, 2) && b.fit("0J/1 ");
            case "minecraft:tripwire_hook" -> b.shape(3, 3) && b.fit("R /1J/2 ");
            case "minecraft:redstone_torch", "framedblocks:framed_redstone_torch" ->
                    b.shape(2, 2) && b.fit("0/N/1");
            case "minecraft:daylight_detector" -> b.fit("000/111/2N2");
            case "create:shaft" -> raw.equals("create:andesite_alloy") && b.fit("0/J/0");
            case "create:gantry_shaft" -> b.fit("0 /K1/0 ");
            case "petrolsparts:bevel_cogwheel" -> b.fit("0J/ 1");
            case "create:water_wheel", "create:large_water_wheel" -> b.fit("0F0/010/0F0");
            case "create:hand_crank" -> b.fit("000/J 1");
            case "create:rope_pulley", "create:elevator_pulley", "create:hose_pulley" ->
                    b.shape(3, 3) && b.fit(" 0 /K1K/ 2 ");
            case "create:belt_connector" -> b.fit("000/C C/000");
            case "create:gearbox" -> b.fit("J0J/010/ 0 ");
            case "create:vertical_gearbox" -> b.fit("0J0/ 1 /0J0");
            case "create:mechanical_bearing", "create:windmill_bearing", "create:clockwork_bearing" ->
                    b.fit(" 0 /J1J/ 2 ");
            case "minecraft:note_block" -> b.fit("0C0/F1F/000");
            case "minecraft:jukebox" -> b.with("minecraft:note_block").fit("0R0/0X0/010");
            case "supplementaries:flute" -> b.fit("0 /0J/0 ");
            case "iceandfire:dragon_flute" -> b.bind("#exile_core:cordage", null);
            case "create:steam_whistle" -> b.fit("0/R/1");
            default -> false;
        };
    }

    private static boolean instrument(Batch b) {
        return switch (b.out) {
            case "immersive_melodies:flute", "immersive_melodies:didgeridoo",
                 "immersive_melodies:bagpipe" -> b.bind("#exile_core:cordage", null);
            case "immersive_melodies:lute", "immersive_melodies:vielle",
                 "immersive_melodies:tiny_drum", "immersive_melodies:piano",
                 "immersive_melodies:ender_bass" -> b.bind(FRAME, null);
            case "immersive_melodies:triangle", "immersive_melodies:trumpet",
                 "immersive_melodies:handpan" -> b.bind("#c:rods/brass", null);
            default -> false;
        };
    }
}
