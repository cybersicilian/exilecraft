package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorkshopRecipesTest {
    private final Map<String, JsonElement> recipes = new HashMap<>();

    private JsonObject add(String key, String out, int count, String pattern, String... inputs) {
        JsonObject r = new JsonObject();
        r.add("result", result(out, count));
        if (pattern == null) {
            r.addProperty("type", "minecraft:stonecutting");
            r.add("ingredient", ingredient(inputs[0]));
        } else if (pattern.isEmpty()) {
            r.addProperty("type", "minecraft:crafting_shapeless");
            JsonArray parts = new JsonArray();
            for (String item : inputs) parts.add(ingredient(item));
            r.add("ingredients", parts);
        } else {
            r.addProperty("type", "minecraft:crafting_shaped");
            JsonArray rows = new JsonArray();
            for (String row : pattern.split("/")) rows.add(row);
            r.add("pattern", rows);
            JsonObject keys = new JsonObject();
            for (int i = 0; i < inputs.length; i++) keys.add(Integer.toString(i), ingredient(inputs[i]));
            r.add("key", keys);
        }
        recipes.put("test:" + key, r);
        return r;
    }

    private void apply(boolean create) { WorkshopRecipes.apply(recipes, s -> s, s -> true, create); }

    private WorkshopRecipes.Batch batch(String name) {
        var r = recipes.get(name).getAsJsonObject();
        String type = text(r.get("type"));
        if (name.startsWith("exile_core:")) {
            assertEquals("create:mechanical_crafting", type);
            type = "minecraft:crafting_shaped";
        }
        return new WorkshopRecipes.Batch(r, id(r.get("result")), type);
    }

    private WorkshopRecipes.Batch hand(String key) { return batch("test:" + key); }
    private WorkshopRecipes.Batch powered(String key) { return batch("exile_core:workshop/test/" + key); }

    @Test void fitHubsAndScrewsByHandOrUseADrivenCrafter() {
        add("gear", "exile_core:tin_gear", 1, " 0 /010/ 0 ", "#c:plates/tin", "#c:rods/tin");
        add("chute", "create:chute", 4, "0/1/0", "#c:plates/iron", "#c:screws");
        add("brass", "create_connected:brass_chute", 4, "0/1/0", "create:brass_sheet", "#c:screws");
        add("bracket", "create:metal_bracket", 4, "111/020", "#c:plates/iron",
                "#c:screws", "create:andesite_alloy");
        apply(true);
        for (String key : new String[]{"gear", "chute", "brass", "bracket"}) {
            String tool = "#exile_core:tools/" + (key.equals("gear") ? "soft_mallets" : "screwdrivers");
            assertEquals("exile_core:tool_shapeless", text(recipes.get("test:" + key).getAsJsonObject().get("type")));
            assertTrue(hand(key).has(tool));
            assertFalse(powered(key).has(tool));
            assertEquals(hand(key).parts.size() - 1, powered(key).parts.size());
            assertEquals(hand(key).count, powered(key).count);
            assertTrue(powered(key).has(key.equals("gear") ? "#c:rods/tin" : "#c:screws"));
        }
    }

    @Test void firstBasketFitsTheHandGrid() {
        add("starter", "exile_core:basket", 1, "01/10", "#c:rods/wooden", "#exile_core:cordage");
        add("withies", "exile_core:basket", 1, "00/00", "exile_wilderness:withy");
        apply(true);
        for (String key : new String[]{"starter", "withies"}) {
            assertTrue(hand(key).has("#exile_core:cordage"));
            assertEquals(4, hand(key).parts.size());
        }
    }

    @Test void keepNeoForgeWoodenChestsAndTheirTrappedChestExclusion() {
        var hopper = add("funnel", "minecraft:hopper", 1, "0 0/010/ 0 ", "#c:ingots/iron", "minecraft:chest");
        JsonObject chest = new JsonObject();
        chest.addProperty("type", "neoforge:difference");
        chest.add("base", ingredient("#c:chests/wooden"));
        chest.add("subtracted", ingredient("#c:chests/trapped"));
        hopper.getAsJsonObject("key").add("1", chest);
        apply(true);
        assertTrue(hand("funnel").parts.contains(chest));
        assertTrue(powered("funnel").parts.contains(chest));
        assertTrue(hand("funnel").has("#c:plates/iron"));
    }

    @Test void metalCostsCoverRemeltingAndShortcutsCannotSkipTheChest() {
        add("bucket", "minecraft:bucket", 1, "0 0/ 0 ", "minecraft:iron_ingot");
        add("bars", "minecraft:iron_bars", 16, "000/000", "minecraft:iron_ingot");
        add("chain", "exile_core:tin_chain", 1, "0/1/0", "#c:nuggets/tin", "#c:ingots/tin");
        add("hopper", "minecraft:hopper", 1, "0 0/010/ 0 ", "minecraft:iron_ingot", "minecraft:chest");
        add("easy", "minecraft:hopper", 1, "010/010/ 0 ", "#c:ingots/iron", "#minecraft:logs");
        add("copper", "create:copper_bars", 4, null, "#c:ingots/copper");
        apply(true);
        assertTrue(hand("bucket").has("#c:rods/iron"));
        assertEquals(3, powered("bucket").parts.size());
        assertTrue(hand("chain").has("#c:rods/tin"));
        assertTrue(powered("chain").has("#c:ingots/tin"));
        assertFalse(recipes.containsKey("test:easy"));
        assertTrue(hand("hopper").has("#c:plates/iron"));
        assertTrue(powered("hopper").has("minecraft:chest"));
        for (String key : new String[]{"bars", "copper"}) {
            assertEquals(16, hand(key).count);
            assertEquals(18, powered(key).count);
            assertEquals(6 * 90, powered(key).count * 30);
            assertEquals(6, powered(key).parts.size());
            assertFalse(hand(key).stone);
        }
    }

    @Test void hardwareMatchesItsStockAcrossStonecuttingOnlyProviders() {
        add("bars", "tfmg:aluminum_bars", 4, null, "#c:ingots/aluminum");
        add("ladder", "alloyed:steel_ladder", 2, null, "#c:plates/steel");
        add("scaffold", "create:brass_scaffolding", 2, null, "#c:ingots/brass");
        add("chain", "dndecor:large_netherite_chain", 1, null, "#c:ingots/netherite");
        add("industrial", "createdeco:industrial_iron_bars", 16, "000/000", "createdeco:industrial_iron_ingot");
        add("block", "dndecor:large_industrial_chain", 1, null, "create:industrial_iron_block");
        add("other", "create:andesite_ladder", 2, null, "create:andesite_alloy");
        apply(true);
        assertTrue(hand("bars").has("#c:rods/aluminum"));
        assertTrue(hand("ladder").has("#c:rods/steel"));
        assertTrue(hand("scaffold").has("#c:rods/brass"));
        assertTrue(hand("chain").has("#c:rods/netherite"));
        assertTrue(hand("industrial").has("#c:rods/cast_iron"));
        assertTrue(hand("block").has("#c:rods/iron"));
        assertTrue(hand("other").has("#c:rods/iron"));
        assertEquals(18, powered("bars").count);
        assertTrue(powered("ladder").has("#c:plates/steel"));
        assertFalse(powered("chain").has("#c:rods/netherite"));
    }

    @Test void generatedWoodsPreserveConditionsAndDirectUpgradesRequireTheHull() {
        var boat = add("boat", "trees:fir_boat", 1, "0 0/000", "#trees:fir_planks");
        boat.add("neoforge:conditions", new JsonArray());
        boat.getAsJsonObject("result").add("components", new JsonObject());
        add("direct", "trees:fir_chest_boat", 1, "010/000", "#trees:fir_planks", "#c:chests/wooden");
        add("cart", "minecraft:chest_minecart", 1, "010/000", "#c:ingots/iron", "#c:chests/wooden");
        add("rail", "create:controller_rail", 6, "0 0/010/020", "#c:ingots/gold", "minecraft:stick", "create:electron_tube");
        add("mount", "trees:fir_hanging_sign", 6, "1 1/000/000", "trees:fir_log", "minecraft:chain");
        var mill = add("shortcut", "trees:fir_hanging_sign", 2, null, "trees:fir_log");
        mill.addProperty("type", "woodworks:sawmill");
        apply(true);
        for (var b : new WorkshopRecipes.Batch[]{hand("boat"), powered("boat")}) {
            assertTrue(b.has("#trees:fir_planks"));
            assertTrue(b.source.has("neoforge:conditions"));
            assertEquals(boat.get("result"), b.source.get("result"));
        }
        assertTrue(hand("boat").has(FRAME));
        assertFalse(powered("boat").has(FRAME));
        assertTrue(hand("direct").has("trees:fir_boat"));
        assertTrue(hand("cart").has("minecraft:minecart"));
        assertTrue(hand("rail").has("create:electron_tube"));
        assertTrue(hand("mount").has(PEG));
        assertFalse(recipes.containsKey("test:shortcut"));
    }

    @Test void homeGoodsAndRiggingKeepTheirMaterialAndPaidConversions() {
        add("pane", "mod:violet_window_pane", 16, "000/000", "mod:violet_window");
        add("rug", "mod:fine_carpet", 3, "00", "mod:fine_wool");
        var dye = add("dye", "mod:fine_carpet", 1, "", "minecraft:white_carpet", "minecraft:red_dye");
        add("book", "minecraft:book", 1, "", "minecraft:paper", "minecraft:paper", "minecraft:paper", "mod:canvas");
        add("lamp", "mcwlights:bell_lantern", 1, " 0 /010/0 0", "minecraft:iron_nugget", "minecraft:torch");
        add("pot", "minecraft:flower_pot", 1, "0 0/ 0 ", "minecraft:brick");
        add("ladder", "mod:fir_ladder", 4, "0 0/010/0 0", "minecraft:stick", "mod:fir_planks");
        apply(true);
        assertSame(dye, recipes.get("test:dye"));
        assertTrue(hand("pane").has(CHISEL));
        assertFalse(powered("pane").has(CHISEL));
        for (var key : new String[]{"rug", "book", "ladder"}) {
            assertTrue(hand(key).has("#exile_core:cordage"));
            assertFalse(powered(key).has("#exile_core:cordage"));
        }
        assertTrue(powered("book").has("mod:canvas"));
        assertTrue(hand("lamp").has("minecraft:lantern"));
        assertTrue(hand("pot").has("#exile_core:pottery/clay"));
    }

    @Test void basicDriveNeedsNoPressAndInstalledPartsAreNeverWaived() {
        add("shaft", "create:shaft", 8, "0/0", "create:andesite_alloy");
        add("wheel", "create:water_wheel", 1, "000/010/000", "#minecraft:planks", "create:shaft");
        add("bearing", "create:windmill_bearing", 1, "0/1/2", "#minecraft:wooden_slabs", "#c:stones",
                "exile_core:installation_sail_boss");
        add("plate", "mod:fir_pressure_plate", 1, "00", "mod:fir_planks");
        add("trigger", "minecraft:stone_pressure_plate", 1, "00", "minecraft:stone");
        add("farm", "minecraft:composter", 1, "0 0/0 0/000", "#minecraft:wooden_slabs");
        add("drum", "immersive_melodies:tiny_drum", 1, "000/121", "minecraft:leather", "minecraft:string", "#minecraft:logs");
        apply(true);
        assertTrue(hand("shaft").shape(2, 3) && hand("shaft").has(PEG));
        assertTrue(hand("wheel").shape(3, 9) && hand("wheel").has(FRAME));
        assertTrue(hand("bearing").has("exile_core:installation_sail_boss"));
        assertTrue(powered("bearing").has("exile_core:installation_sail_boss"));
        assertTrue(hand("plate").has(PEG) && hand("plate").has("#exile_core:cordage"));
        assertTrue(hand("trigger").has("#c:nuggets/iron"));
        assertTrue(hand("farm").has(FRAME));
        assertTrue(hand("drum").has(FRAME));
    }

    @Test void glassRecoveryCannotMultiplyStock() {
        add("window", "create:oak_window", 2, " 0 /010", "minecraft:oak_planks", "#c:glass_blocks/colorless");
        add("gourd", "minecraft:glass_bottle", 2, "", "mod:calabash", "mod:calabash");
        add("lantern", "minecraft:lantern", 1, "000/121/000", "#c:nuggets/iron", "#c:glass_panes", "minecraft:torch");
        apply(true);
        for (String key : new String[]{"window", "gourd"}) {
            for (var b : new WorkshopRecipes.Batch[]{hand(key), powered(key)}) {
                assertEquals(b.count, b.parts.stream().filter(i -> id(i).equals("#c:glass_blocks/colorless")).count());
            }
        }
        assertEquals(4, powered("lantern").parts.stream().filter(i -> id(i).equals("#c:nuggets/iron")).count());
    }

    @Test void poweredYieldUsesThePaidStockAndPreservesVariants() {
        var glass = add("pane", "mod:blue_glass_pane", 16, "000/000", "mod:blue_glass");
        glass.getAsJsonObject("result").add("components", new JsonObject());
        add("carpet", "mod:blue_carpet", 3, "00", "mod:blue_wool");
        add("ordinary", "minecraft:rail", 16, "0 0/010/0 0", "minecraft:iron_ingot", "minecraft:stick");
        add("framed", "framedblocks:framed_fancy_rail", 16, "0 0/010/0 0", "#c:ingots/iron", "mod:frame");
        apply(true);
        assertEquals(16, hand("pane").count);
        assertEquals(16, glass.getAsJsonObject("result").get("count").getAsInt());
        assertEquals(20, powered("pane").count);
        assertTrue(powered("pane").source.getAsJsonObject("result").has("components"));
        assertTrue(powered("pane").has("mod:blue_glass"));
        assertTrue(powered("pane").count * 250 < 6 * 1000);
        assertEquals(3, hand("carpet").count);
        assertEquals(4, powered("carpet").count);
        for (String key : new String[]{"ordinary", "framed"}) {
            assertEquals(16, hand(key).count);
            assertEquals(18, powered(key).count);
        }
    }

    @Test void noBonusForRecutsNonstandardBatchesOrSpecialRails() {
        add("window", "mod:oak_window_pane", 16, "000/000", "mod:oak_window");
        add("size", "mod:mirror_pane", 12, "000/000", "mod:mirror_glass");
        add("grate", "mod:rusty_bars", 16, "000/000", "mod:rusty_grate");
        add("signal", "minecraft:powered_rail", 6, "0 0/010/020", "minecraft:gold_ingot", "minecraft:stick", "minecraft:redstone");
        add("reduced", "minecraft:rail", 16, "0 0/010/010", "minecraft:iron_ingot", "minecraft:stick");
        apply(true);
        for (String key : new String[]{"window", "size", "grate", "signal", "reduced"})
            assertEquals(hand(key).count, powered(key).count, key);
    }

    @Test void noCreateMeansNoSyntheticMachineAndUnknownShapesSurvive() {
        add("boat", "mod:elm_boat", 1, "0 0/000", "mod:elm_planks");
        var alternate = add("rare", "create:windmill_bearing", 1, "0", "mod:restored_bearing");
        apply(false);
        assertTrue(hand("boat").has(FRAME));
        assertSame(alternate, recipes.get("test:rare"));
        assertEquals(2, recipes.size());
    }

    @Test void preparedPartsCanReplaceOperationsWithoutGivingTheBenchMachineYield() {
        add("skiff", "everycomp:pack/test/cedar_boat", 1, "0 0/000", "test:cedar_planks");
        add("contact", "create:redstone_contact", 2, " 1 /020/000",
                "minecraft:cobblestone", "#c:plates/iron", "#c:dusts/redstone");
        add("candle", "minecraft:candle", 1, "0/1", "#c:strings", "#c:wax");
        add("rudder", "create_high_seas:rudder", 1, "0/1", "create:copycat_panel", "create_high_seas:white_sail");
        add("casement", "create:cedar_window", 2, " 0 /010", "test:cedar_planks", "#c:glass_blocks/colorless");
        apply(true);
        assertTrue(hand("skiff").has("#exile_core:boat_paddles"));
        assertTrue(hand("skiff").has("#exile_core:boat_fasteners"));
        assertTrue(hand("skiff").has("#exile_core:cordage"));
        assertEquals(5, powered("skiff").parts.size());
        assertTrue(hand("contact").has("#c:wires/copper"));
        assertFalse(powered("contact").has("#c:wires/copper"));
        assertEquals(2, hand("contact").count);
        assertEquals(2, powered("contact").count);
        assertEquals(2, hand("candle").parts.size());
        assertTrue(hand("candle").has("#exile_core:cordage"));
        assertEquals(1, hand("candle").count);
        assertEquals(3, powered("candle").count);
        assertEquals(3, powered("candle").parts.stream().filter(i -> id(i).equals("#c:wax")).count());
        for (var name : new String[]{"rudder", "casement"}) {
            assertTrue(hand(name).has("#exile_core:seals"));
            assertFalse(powered(name).has("#exile_core:seals"));
        }
    }

    @Test void drivenDoorLineOnlyUsesTheSimpleFittedPanel() {
        var wood = add("door", "trees:cedar_door", 3, "00/00/00", "trees:cedar_planks");
        var iron = add("iron", "minecraft:iron_door", 3, "00/00/00", "#c:ingots/iron");
        recipes.put("test:door", ShelterUpgrades.upgrade(wood));
        recipes.put("test:iron", ShelterUpgrades.upgrade(iron));
        apply(true);
        assertTrue(hand("door").has(HINGE));
        assertEquals(1, hand("door").count);
        assertEquals(2, powered("door").count);
        assertEquals(6, powered("door").parts.size());
        assertTrue(powered("door").has("trees:cedar_planks"));
        assertFalse(recipes.containsKey("exile_core:workshop/test/iron"));
    }


    @Test void finishingOnlyChargesNewWorkAndPreservesTheStockAndInserts() {
        add("chest", "exile_core:elm_chest", 1, "010/0 0/000", "trees:elm_planks", "#c:rods/copper");
        add("plate", "everycomp:pack/trees/elm_pressure_plate", 1, "00", "trees:elm_planks");
        add("lamp", "createdeco:green_brass_lamp", 1, "0/1/2", "#c:nuggets/brass",
                "minecraft:glow_berries", "#c:plates/brass");
        add("chair", "handcrafted:elm_chair", 2, "1 /00/22", "trees:elm_planks", "trees:elm_slab", "minecraft:stick");
        add("seat", "create:red_seat", 1, "", "minecraft:red_wool", "#minecraft:wooden_slabs");
        add("compat", "everycomp:if/trees/elm_chair", 1, "", "#minecraft:wooden_slabs",
                "trees:elm_planks", "minecraft:red_wool");
        add("dye", "create:blue_seat", 1, "", "#c:dyes/blue", "#create:seats");
        add("mount", "interiors:red_chair", 1, "", "#minecraft:planks", "create:red_seat");
        add("full", "test:elm_table", 1, "000/010/000", "trees:elm_planks", "test:design_inlay");
        apply(true);
        assertTrue(hand("plate").has("#exile_core:cordage"));
        assertFalse(hand("plate").has("#c:nuggets/iron"));
        assertTrue(hand("chest").has(HINGE));
        assertTrue(hand("chest").has("#c:rods/copper"));
        assertEquals(8, powered("chest").parts.size());
        assertTrue(hand("lamp").has("#c:glass_panes"));
        assertTrue(powered("lamp").has("minecraft:glow_berries"));
        assertTrue(hand("chair").has("#exile_core:fasteners"));
        assertEquals(2, hand("chair").count);
        assertEquals(5, powered("chair").parts.size());
        for (var name : new String[]{"seat", "compat"}) {
            assertTrue(hand(name).has("#exile_core:cordage"));
            assertFalse(powered(name).has("#exile_core:cordage"));
        }
        for (var name : new String[]{"dye", "mount", "full"})
            assertFalse(recipes.containsKey("exile_core:workshop/test/" + name));
        assertTrue(hand("full").has("test:design_inlay"));
    }

    @Test void drivenScaffoldingClearsTheTimberFrameWithoutChangingTheBambooRecipe() {
        add("staging", "minecraft:scaffolding", 6, "010/0 0/0 0", "#c:rods/wooden", "undergarden:twistytwig");
        add("bamboo", "minecraft:scaffolding", 6, "010/0 0/0 0", "minecraft:bamboo", "#c:strings");
        apply(true);
        for (String key : new String[]{"staging", "bamboo"}) {
            assertTrue(hand(key).has(PEG));
            assertFalse(powered(key).has(PEG));
            assertTrue(powered(key).quantities(6, 1));
            assertEquals(6, powered(key).count);
        }
        assertEquals("010", powered("bamboo").source.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("010", powered("staging").source.getAsJsonArray("pattern").get(1).getAsString());
        assertTrue(powered("staging").has("undergarden:twistytwig"));
    }

    @Test void generatedStoolsAndVerticalSlabsKeepTheirOriginalOutlinesFree() {
        add("bench", "brewery:bench", 2, "000/0 0", "#minecraft:planks");
        add("pub", "brewery:table", 1, "000/ 0 / 0 ", "#minecraft:planks");
        var stool = add("cook", "kaleidoscope_cookery:kalc/trees/cook_stool_cedar", 1, "000/0 0", "minecraft:oak_planks");
        var plank = swap(stool, "0");
        var shutter = add("louver", "everycomp:mcw/trees/cedar_louvered_shutter", 3, "0/0/0", "minecraft:oak_slab");
        var slab = swap(shutter, "0");
        apply(true);
        assertTrue(hand("bench").has("#exile_core:fasteners"));
        assertTrue(hand("louver").has(HINGE));
        assertNotEquals(hand("bench").source.get("pattern"), hand("cook").source.get("pattern"));
        assertNotEquals(powered("bench").source.get("pattern"), powered("cook").source.get("pattern"));
        assertNotEquals(powered("bench").source.get("pattern"), powered("pub").source.get("pattern"));
        assertEquals(5, powered("bench").parts.size());
        assertEquals(2, powered("bench").count);
        assertEquals(plank, powered("cook").stock.getFirst());
        assertNotEquals(shutter.get("pattern"), powered("louver").source.get("pattern"));
        assertEquals(slab, powered("louver").stock.getFirst());
        assertEquals(3, powered("louver").parts.size());
        assertEquals(3, powered("louver").count);
    }

    @Test void sharedMaterialsKeepFurnitureAndBannersSelectableOnBothGrids() {
        String stick = "minecraft:stick", boards = "test:pine_planks";
        add("desk", "furniture:pine_desk", 1, "111/0 0/0 0", stick, boards);
        add("table", "alpinewhispers:pine_table", 1, "111/0 0/0 0", stick, boards);
        add("stand", "handcrafted:pine_nightstand", 2, "000/010", boards, "#handcrafted:chests");
        var trim = add("trim", "hearth_and_timber:pine_window_casing", 3, "000/0 0/111", stick, "test:pine_slab");
        trim.add("neoforge:conditions", new JsonArray());
        trim.add("fabric:load_conditions", new JsonArray());
        add("skyroot", "ascended_quark:skyroot_stool", 1, "000/111", "#minecraft:wool", "aether:skyroot_slab");
        add("seat", "quark:red_stool", 4, "000/111", "minecraft:red_wool", "#minecraft:wooden_slabs");
        add("tea", "kaleidoscope_cookery:tea_banner", 1, "000/000/1  ", "minecraft:red_wool", stick);
        add("other", "test:pine_desk", 2, "11 /000/0 0", stick, boards);
        var original = new HashMap<>(recipes);
        apply(true);
        for (String name : new String[]{"desk", "table", "stand", "trim", "skyroot", "tea", "other"}) {
            JsonObject source = original.get("test:" + name).getAsJsonObject();
            var before = new WorkshopRecipes.Batch(source, id(source.get("result")), text(source.get("type")));
            var after = powered(name);
            assertEquals(before.count, after.count);
            assertEquals(before.parts.stream().map(Object::toString).sorted().toList(),
                    after.parts.stream().map(Object::toString).sorted().toList());
            assertEquals(name.equals("other"), source.get("pattern").equals(after.source.get("pattern")), name);
        }
        assertNotEquals(hand("seat").source.get("pattern"), hand("skyroot").source.get("pattern"));
        assertNotEquals(powered("seat").source.get("pattern"), powered("skyroot").source.get("pattern"));
        assertTrue(hand("skyroot").has("#exile_core:cordage"));
        for (String key : new String[]{"neoforge:conditions", "fabric:load_conditions"}) {
            assertEquals(trim.get(key), hand("trim").source.get(key));
            assertEquals(trim.get(key), powered("trim").source.get(key));
        }
    }

    @Test void unifiedCastIronProfilesDoNotShareAnOutline() {
        add("bars", "tfmg:cast_iron_bars", 3, null, "#c:ingots/cast_iron");
        add("industrial", "createdeco:industrial_iron_bars", 16, "000/000", "#c:ingots/cast_iron");
        add("ladder", "tfmg:cast_iron_ladder", 2, null, "#c:ingots/cast_iron");
        add("steps", "createdeco:industrial_iron_ladder", 2, null, "#c:ingots/cast_iron");
        apply(true);
        for (var pair : new String[][] {{"bars", "industrial"}, {"ladder", "steps"}}) {
            for (String name : pair) {
                var bill = hand(name);
                assertTrue(bill.has("#c:rods/cast_iron"));
                assertTrue(bill.has("#c:ingots/cast_iron"));
                assertEquals(2, bill.stock.size());
                int rods = pair[0].equals("bars") ? 4 : 2;
                assertEquals(rods, bill.parts.stream().filter(x -> id(x).equals("#c:rods/cast_iron")).count());
                assertEquals(rods == 4 ? 8 : 5, bill.parts.size());
            }
            assertFalse(hand(pair[0]).source.get("pattern").equals(hand(pair[1]).source.get("pattern")));
            assertFalse(powered(pair[0]).source.get("pattern").equals(powered(pair[1]).source.get("pattern")));
        }
        assertEquals(18, powered("bars").count);
        assertEquals(6, powered("bars").parts.size());
        assertEquals(3, powered("ladder").parts.size());
    }

    @Test void aPaneRecolourNeverTradesAwayTwoPanesForFittings() {
        add("dye", "minecraft:red_stained_glass_pane", 8, "000/010/000", "minecraft:glass_pane", "#c:dyes/red");
        add("trim", "beachparty:palm_glass_pane", 8, "000/010/000", "minecraft:glass_pane", "trees:palm_planks");
        add("light", "bloomingnature:elm_window", 16, "000/010/000", "trees:elm_planks", "minecraft:glass_pane");
        add("block", "twilightforest:canopy_window", 4, "101/000/101", "trees:elm_planks", "#c:glass_blocks");
        apply(true);
        for (String name : new String[]{"dye", "trim"}) {
            assertEquals(8, hand(name).count);
            assertEquals(8, hand(name).parts.stream().filter(i -> id(i).equals("minecraft:glass_pane")).count());
            assertFalse(recipes.containsKey("exile_core:workshop/test/" + name));
        }
        for (String name : new String[]{"light", "block"}) {
            assertTrue(hand(name).has(FRAME));
            assertTrue(hand(name).has("#exile_core:seals"));
            for (var window : new WorkshopRecipes.Batch[]{hand(name), powered(name)}) {
                assertEquals(4, window.count);
                assertEquals(4, window.parts.stream().filter(i -> id(i).contains("glass")).count());
            }
        }
    }

    @Test void aChestAndOnePlankAreNotACargoBoat() {
        add("jacaranda", "werewolves:jacaranda_chest_boat", 1, "", "#c:chests/wooden", "werewolves:jacaranda_planks");
        add("magic", "werewolves:magic_chest_boat", 1, "", "werewolves:magic_planks", "minecraft:chest");
        add("upgrade", "minecraft:oak_chest_boat", 1, "", "minecraft:oak_boat", "minecraft:chest");
        add("tea", "kaleidoscope_cookery:tea_banner", 1, "000/000/1  ", "minecraft:red_wool", "minecraft:stick");
        apply(true);
        assertTrue(hand("jacaranda").has("werewolves:jacaranda_boat") && hand("jacaranda").has("#c:chests/wooden"));
        assertTrue(hand("magic").has("werewolves:magic_boat") && hand("magic").has("minecraft:chest"));
        assertTrue(hand("upgrade").has("minecraft:oak_boat") && hand("upgrade").parts.size() == 2);
        assertFalse(recipes.containsKey("exile_core:workshop/test/jacaranda"));
        assertTrue(hand("tea").has("#exile_core:cordage") && hand("tea").has("#c:nuggets/iron"));
        assertEquals(7, powered("tea").parts.size());
    }

    @Test void aPressedBoardPaysForBothSlabsEvenAtMaximumChipRecovery() {
        add("board", "createdieselgenerators:chip_wood_block", 1, "00/00", "createdieselgenerators:wood_chip");
        apply(true);
        assertEquals(9, hand("board").parts.size());
        assertEquals(8, powered("board").parts.size());
        assertEquals(1, powered("board").count);
    }

    @Test void threeLogShaftVariantsKeepTheColumnAndAreNotFreeJoints() {
        add("wood", "createcasing:oak_shaft", 12, "0/0/0", "minecraft:stripped_oak_log");
        add("coat", "createcasing:brass_shaft", 1, "", "#create:shafts", "#c:plates/brass");
        add("wick", "exile_core:davy_lamp", 1, " 0 /010/ 2 ", "#c:nuggets/iron", "minecraft:iron_bars", "#c:ingots/copper");
        add("buoy", "create_high_seas:buoy", 1, "010/1 1/010", "minecraft:white_wool", "minecraft:red_wool");
        apply(true);
        assertTrue(hand("wood").has(PEG));
        assertEquals(12, hand("wood").count);
        assertEquals(3, powered("wood").parts.size());
        assertFalse(hand("coat").has(PEG));
        assertTrue(hand("wick").has("minecraft:iron_bars") && hand("wick").has("#exile_core:cordage"));
        assertTrue(hand("buoy").has("#exile_core:cordage"));
        assertEquals(8, powered("buoy").parts.size());
    }

    private JsonObject swap(JsonObject recipe, String symbol) {
        var keys = recipe.getAsJsonObject("key");
        var wrapper = new JsonObject();
        wrapper.addProperty("type", "moonlight:block_type_swap");
        wrapper.addProperty("block_type", "minecraft:wood_type");
        wrapper.addProperty("from", "minecraft:oak");
        wrapper.addProperty("to", "trees:cedar");
        wrapper.add("ingredient", keys.get(symbol));
        keys.add(symbol, wrapper);
        return wrapper;
    }

    @Test void generatedStockRetainsSpeciesWhenGlassPrecedesTheWood() {
        var door = add("door", "everycomp:mcd/trees/cedar_barn_glass_door", 3, "AA/BB/BB");
        door.getAsJsonObject("key").add("A", ingredient("minecraft:glass_pane"));
        door.getAsJsonObject("key").add("B", ingredient("minecraft:oak_planks"));
        var pane = swap(door, "A");
        var planks = swap(door, "B");
        recipes.put("test:door", ShelterUpgrades.upgrade(door));
        var window = add("window", "everycomp:c/trees/cedar_window", 2, " 0 /010",
                "minecraft:oak_planks", "#c:glass_blocks/colorless");
        swap(window, "0");
        var block = swap(window, "1");
        var ladder = add("ladder", "everycomp:q/trees/cedar_ladder", 3, "0 0/010/0 0",
                "minecraft:stick", "minecraft:spruce_planks");
        swap(ladder, "0");
        var rung = swap(ladder, "1");
        add("blind", "everycomp:mcw/trees/cedar_blinds", 3, "111/000/000",
                "minecraft:stick", "minecraft:oak_slab");
        add("ranch", "everycomp:mct/trees/cedar_ranch_trapdoor", 2, "101/000/101",
                "minecraft:stick", "minecraft:oak_log");
        apply(true);
        assertTrue(hand("door").has(FRAME) && hand("door").has(HINGE));
        assertEquals(1, hand("door").count);
        assertEquals(2, hand("door").parts.stream().filter(pane::equals).count());
        assertEquals(4, hand("door").parts.stream().filter(planks::equals).count());
        assertTrue(hand("window").has("#exile_core:seals"));
        for (var route : new WorkshopRecipes.Batch[]{hand("window"), powered("window")}) {
            assertEquals(2, route.parts.stream().filter(block::equals).count());
            assertTrue(route.parts.contains(planks));
        }
        assertTrue(hand("ladder").has("#exile_core:cordage"));
        assertTrue(hand("ladder").parts.contains(rung));
        assertTrue(hand("blind").has("#exile_core:cordage"));
        assertTrue(hand("ranch").has(HINGE));
        assertEquals(1, hand("ranch").count);
        assertEquals(2, powered("ranch").count);
    }

    @Test void neverRecoverAWholeStoneFromOneSlabOrMoreChipsThanTheRungsCost() {
        add("self", "test:stone_slab", 2, null, "test:stone_slab");
        add("finish", "test:polished_stone", 1, null, "#garnished:stone_types/stone");
        add("recut", "test:polished_stone_slab", 1, null, "#garnished:stone_types/stone");
        add("full", "bloomingnature:chiseled_slate", 4, "00/00", "bloomingnature:slate_slab");
        var crusher = new JsonObject();
        crusher.addProperty("type", "create:crushing");
        var drops = new JsonArray();
        var bonus = result("createdieselgenerators:wood_chip", 1);
        bonus.addProperty("chance", 0.5);
        drops.add(result("createdieselgenerators:wood_chip", 8));
        drops.add(bonus);
        crusher.add("results", drops);
        var inputs = new JsonArray();
        inputs.add(ingredient("minecraft:ladder"));
        crusher.add("ingredients", inputs);
        recipes.put("alternate:wood", crusher);
        apply(true);
        assertFalse(recipes.containsKey("test:self"));
        var filter = hand("finish").stock.getFirst().getAsJsonObject();
        assertEquals("neoforge:difference", text(filter.get("type")));
        assertEquals("#garnished:stone_types/stone", id(filter.get("base")));
        assertTrue(filter.getAsJsonArray("subtracted").contains(ingredient("#minecraft:slabs")));
        assertTrue(hand("recut").has("#garnished:stone_types/stone"));
        assertEquals(2, hand("full").count);
        assertTrue(hand("full").has(CHISEL));
        assertEquals(2, powered("full").count);
        var recovered = recipes.get("alternate:wood").getAsJsonObject().getAsJsonArray("results");
        assertEquals(3, recovered.get(0).getAsJsonObject().get("count").getAsInt());
        assertEquals(bonus, recovered.get(1));
        assertEquals(8, drops.get(0).getAsJsonObject().get("count").getAsInt());
    }

    @Test void aSlidingPanelHasAControlEvenWhenTheMachineFormsThePivots() {
        add("sliding", "mcwdoors:sliding_glass_door", 2, "01/01/01", "minecraft:iron_ingot", "minecraft:glass_pane");
        var repaint = add("repaint", "mcwdoors:garage_black_door", 8, "000/010/000",
                "mcwdoors:garage_white_door", "minecraft:black_dye").deepCopy();
        apply(true);
        assertTrue(hand("sliding").has("minecraft:lever"));
        assertEquals(2, hand("sliding").parts.stream().filter(i -> id(i).equals("#c:screws")).count());
        assertFalse(powered("sliding").has("#c:screws"));
        assertTrue(powered("sliding").has("minecraft:lever"));
        assertFalse(powered("sliding").has("minecraft:copper_ingot"));
        assertEquals(1, powered("sliding").count);
        assertEquals(repaint, recipes.get("test:repaint"));
    }

    @Test void formingWireAndSheetByHandDoesNotNeedTheSpecialistParts() {
        add("desk", "create:desk_bell", 1, "", "create:andesite_casing", "#c:plates/gold");
        add("whistle", "railways:conductor_whistle", 1, "", "#c:ingots/copper", "#c:nuggets/brass");
        add("button", "trees:palm_button", 2, "", "trees:palm_planks");
        WorkshopRecipes.apply(recipes, s -> s, s -> !s.endsWith("_foil") && !s.endsWith("_spring"), true);
        assertTrue(hand("desk").has("#c:wires/copper"));
        assertTrue(hand("whistle").has("#c:plates/brass"));
        assertEquals(1, hand("button").count);
        assertFalse(powered("desk").has("#c:wires/copper"));
        assertFalse(powered("whistle").has("#c:plates/brass"));
    }
}
