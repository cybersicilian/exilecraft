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
        assertTrue(hand("pot").has("minecraft:clay_ball"));
    }

    @Test void basicDriveNeedsNoPressAndInstalledPartsAreNeverWaived() {
        add("shaft", "create:shaft", 8, "0/0", "create:andesite_alloy");
        add("wheel", "create:water_wheel", 1, "000/010/000", "#minecraft:planks", "create:shaft");
        add("bearing", "create:windmill_bearing", 1, "0/1/2", "#minecraft:wooden_slabs", "#c:stones",
                "exile_core:installation_sail_boss");
        add("plate", "mod:fir_pressure_plate", 1, "00", "mod:fir_planks");
        add("farm", "minecraft:composter", 1, "0 0/0 0/000", "#minecraft:wooden_slabs");
        add("drum", "immersive_melodies:tiny_drum", 1, "000/121", "minecraft:leather", "minecraft:string", "#minecraft:logs");
        apply(true);
        assertTrue(hand("shaft").shape(2, 3) && hand("shaft").has(PEG));
        assertTrue(hand("wheel").shape(3, 9) && hand("wheel").has(FRAME));
        assertTrue(hand("bearing").has("exile_core:installation_sail_boss"));
        assertTrue(powered("bearing").has("exile_core:installation_sail_boss"));
        assertTrue(hand("plate").has("#c:nuggets/iron"));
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
}
