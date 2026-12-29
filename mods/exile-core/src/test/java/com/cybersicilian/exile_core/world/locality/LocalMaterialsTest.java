package com.cybersicilian.exile_core.world.locality;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The pack's own table (material_locality/base.json) over pieces built of out-of-place materials. */
class LocalMaterialsTest {
    static final LocalityTable T = load();

    static LocalityTable load() {
        Path p = Path.of("src/main/resources/data/exile_core/exile/material_locality/base.json");
        if (!Files.exists(p)) p = Path.of("mods/exile-core").resolve(p);
        try (var r = new InputStreamReader(Files.newInputStream(p), StandardCharsets.UTF_8)) {
            return LocalityTable.parse(List.of(JsonParser.parseReader(r).getAsJsonObject()));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static Map<String, String> plan(String region, String wealth, Map<String, Integer> counts) {
        return LocalMaterials.plan(T, T.regions().get(region), T.wealth().get(wealth), counts, id -> true);
    }

    @Test
    void humbleHomesFitBothPiecesEvenWhenAllTheTimberIsLocal() {
        var home = T.regions().get("temperate");
        var furniture = Map.of("minecraft:oak_door", 2, "minecraft:blue_bed", 2, "minecraft:iron_door", 2,
                "minecraft:oak_trapdoor", 1, "other:blue_bed", 2);
        var expected = Map.of("minecraft:oak_door", "exile_core:wattle_door", "minecraft:blue_bed", "meadow:straw_bed");
        for (String prefix : List.of("wayworks_town/steading/crown", "wayworks_town/hamlet/sun_2",
                "wayworks_live/steading_crown_12", "wayworks_live/hamlet_sun_34", "wayworks_live/site_camp_any_1")) {
            var tier = T.wealth(T.rule("exile_command:" + prefix));
            assertEquals(expected, LocalMaterials.plan(T, home, tier, furniture, id -> true));
            expected.forEach((from, to) ->
                    assertEquals(to, LocalMaterials.swap(T, home, tier, from, id -> true)));
        }
        for (String path : List.of("wayworks_town/hub/crown", "wayworks_live/hub_sun_34", "wayworks_inn/sun")) {
            var tier = T.wealth(T.rule("exile_command:" + path));
            assertTrue(LocalMaterials.plan(T, home, tier, furniture, id -> true).isEmpty());
        }
    }

    @Test
    void furnitureIsIndependentOfImportsAndOptionalBlocks() {
        var desert = T.regions().get("desert");
        var tier = T.wealth().get("humble");
        var bed = Map.of("minecraft:red_bed", 2);
        assertEquals(Map.of("minecraft:red_bed", "meadow:straw_bed"), plan("deep", "humble", bed));
        assertTrue(LocalMaterials.plan(T, desert, tier, bed, id -> false).isEmpty());
        var imports = Map.of("minecraft:birch_door", 2, "minecraft:birch_planks", 100);
        assertEquals("exile_core:wattle_door", plan("desert", "humble", imports).get("minecraft:birch_door"));
        assertEquals("minecraft:acacia_door", LocalMaterials.plan(T, desert, tier, imports,
                id -> id.startsWith("minecraft:")).get("minecraft:birch_door"));
    }


    /** The "tide" tradition's hall: calcite walls, birch, oxidized copper roof. */
    private static final Map<String, Integer> TIDE_HALL = Map.of(
            "minecraft:calcite", 400, "minecraft:birch_planks", 300, "minecraft:stripped_birch_log", 120,
            "minecraft:oxidized_cut_copper_stairs", 160, "minecraft:oxidized_cut_copper_slab", 20,
            "minecraft:cyan_terracotta", 40, "minecraft:glass_pane", 30);

    @Test
    void geologyPreservesSignatureStoneAndDoesNotDuplicateFamilies() {
        var desert = T.regions().get("desert");
        assertEquals(desert, desert.withRock("sandstone"));
        assertEquals(List.of("sandstone", "shale", "mud", "cobblestone"), desert.withRock("shale").stones());
        assertEquals(desert, desert.withRock(null));
        var deep = T.regions().get("deep");
        assertEquals(deep, deep.withRock("shale"));
        assertEquals(null, T.rockFamily("minecraft:oak_log"));
        assertEquals(null, T.rockFamily("absent:stone"));
    }

    @Test
    void localStoneHasMatchingStairsAndMissingCutsFallBackLocally() {
        var home = T.regions().get("temperate");
        var humble = T.wealth().get("humble");
        var stairs = "minecraft:deepslate_brick_stairs";
        Map.of("quark:shale", "quark:shale_bricks_stairs", "create:limestone", "create:cut_limestone_brick_stairs",
                "bloomingnature:cragstone", "bloomingnature:cragstone_brick_stairs").forEach((rock, expected) -> {
            var region = home.withRock(T.rockFamily(rock));
            assertEquals(expected, LocalMaterials.swap(T, region, humble, stairs, id -> true));
            assertEquals(expected, LocalMaterials.plan(T, region, humble, Map.of(stairs, 3), id -> true).get(stairs));
            assertEquals(LocalMaterials.swap(T, home, humble, stairs, id -> true),
                    LocalMaterials.swap(T, region, humble, stairs, id -> id.startsWith("minecraft:")));
        });
        assertEquals(LocalMaterials.swap(T, home, humble, stairs, id -> true),
                LocalMaterials.swap(T, home.withRock("basalt"), humble, stairs, id -> true));
    }

    @Test
    void aDesertHamletBuildsInSandstoneAndAcacia() {
        Map<String, String> p = plan("desert", "humble", TIDE_HALL);
        assertEquals("minecraft:sandstone", p.get("minecraft:calcite"));
        assertEquals("minecraft:acacia_planks", p.get("minecraft:birch_planks"));
        assertEquals("minecraft:stripped_acacia_log", p.get("minecraft:stripped_birch_log"));
        // Copper roofing is imported: it becomes the second local timber's stairs (acacia is taken by the birch).
        assertEquals("minecraft:oak_stairs", p.get("minecraft:oxidized_cut_copper_stairs"));
        assertFalse(p.containsKey("minecraft:cyan_terracotta"));   // fired clay: anywhere
        assertFalse(p.containsKey("minecraft:glass_pane"));        // not judged
    }

    @Test
    void onTheCoastTheTideHallKeepsItsCopperAndBirch() {
        Map<String, String> p = plan("coast", "humble", TIDE_HALL);
        assertFalse(p.containsKey("minecraft:birch_planks"));
        assertFalse(p.containsKey("minecraft:oxidized_cut_copper_stairs"));
        assertEquals("minecraft:sandstone", p.get("minecraft:calcite"));   // calcite is a mountain stone
    }

    @Test
    void wealthKeepsSmallImportsAsAccentsButNeverTheBulk() {
        Map<String, Integer> manor = Map.of("minecraft:spruce_planks", 600, "minecraft:cobblestone", 300,
                "minecraft:quartz_pillar", 40, "minecraft:gold_block", 4);
        Map<String, String> humble = plan("temperate", "humble", manor);
        assertTrue(humble.containsKey("minecraft:quartz_pillar"));
        assertTrue(humble.containsKey("minecraft:gold_block"));
        Map<String, String> prosperous = plan("temperate", "prosperous", manor);
        assertTrue(prosperous.containsKey("minecraft:gold_block"));         // luxury needs a wealthy house
        Map<String, String> wealthy = plan("temperate", "wealthy", manor);
        assertFalse(wealthy.containsKey("minecraft:quartz_pillar"));
        assertFalse(wealthy.containsKey("minecraft:gold_block"));
        // Spruce is local to the temperate woods; the bulk stays.
        assertFalse(wealthy.containsKey("minecraft:spruce_planks"));
        // In the desert even a palace's spruce frame is local timber.
        assertEquals("minecraft:acacia_planks", plan("desert", "palatial", manor).get("minecraft:spruce_planks"));
    }

    @Test
    void twoImportedStonesStayTwoLocalStones() {
        Map<String, Integer> keep = Map.of("minecraft:deepslate_bricks", 500, "minecraft:polished_deepslate_stairs", 80,
                "minecraft:tuff_bricks", 200, "minecraft:tuff_brick_wall", 30);
        Map<String, String> p = plan("temperate", "humble", keep);
        assertEquals("minecraft:stone_bricks", p.get("minecraft:deepslate_bricks"));
        assertEquals("minecraft:stone_brick_stairs", p.get("minecraft:polished_deepslate_stairs"));
        assertEquals("minecraft:cobblestone_wall", p.get("minecraft:tuff_brick_wall"));
        assertEquals("minecraft:cobblestone", p.get("minecraft:tuff_bricks"));
        // Underground the same keep is local.
        assertTrue(plan("deep", "humble", keep).isEmpty());
    }

    @Test
    void wonderKeepsItsDesign() {
        assertTrue(plan("temperate", "wonder", Map.of("minecraft:blackstone", 900, "minecraft:purpur_block", 100)).isEmpty());
    }

    @Test
    void templateRulesTakeTheLongestPrefix() {
        assertEquals("humble", T.wealth(T.rule("exile_command:wayworks_town/hamlet/crown_2")).name());
        assertEquals("prosperous", T.wealth(T.rule("exile_command:wayworks_town/hub/sun")).name());
        assertEquals(null, T.rule("minecraft:village/plains/houses/plains_small_house_1"));
    }

    @Test
    void traditionsFollowTheRegion() {
        String[] all = {"crown", "hearth", "forge", "root", "tide", "watch", "warren", "cinder", "sun", "hollow", "fen", "fell", "light"};
        assertEquals(List.of("tide", "light"), T.traditionsIn("coast", all));
        assertTrue(T.traditionsIn("desert", all).contains("sun"));
        assertFalse(T.traditionsIn("desert", all).contains("fen"));
        assertEquals(all.length, T.traditionsIn("nowhere", all).size());
    }

    @Test
    void regionsMatchInFileOrder() {
        assertEquals("desert", T.region(m -> m.equals("#c:is_desert")).name());
        assertEquals("temperate", T.region(m -> false).name());
    }
}
