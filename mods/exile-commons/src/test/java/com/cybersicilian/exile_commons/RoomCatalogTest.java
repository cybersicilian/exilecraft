package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTraits;
import com.cybersicilian.exile_commons.room.RoomCatalog;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeNeeds;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The long list of rooms written as data (2026-12-10): each needs its fixture and wins over the type it grows from. */
class RoomCatalogTest {
    private static RoomSummary room(Map<String, Integer> furniture, Set<String> work) {
        return room(furniture, work, Map.of("oak_planks", 60), 2, Map.of());
    }

    private static RoomSummary room(Map<String, Integer> furniture, Set<String> work, Map<String, Integer> walls, int windows,
                                    Map<String, Integer> traits) {
        return new RoomSummary(60, furniture, Map.of(), walls, work, 12, windows, 1, 0).withTraits(traits);
    }

    private static RoomType best(RoomSummary room) {
        return RoomTypeRules.classify(room).best();
    }

    @Test
    void everyRoomLoadsWithNameAndChecklist() throws Exception {
        JsonObject lang;
        try (var in = RoomCatalogTest.class.getResourceAsStream("/assets/exile_commons/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        assertEquals(60, RoomCatalog.types().size());   // Includes the sauna (#3723).
        RoomSummary empty = room(Map.of(), Set.of());
        Set<String> names = new HashSet<>();
        for (RoomType t : RoomCatalog.types()) {
            RoomCatalog.Entry e = RoomCatalog.get(t);
            String name = lang.get("exile_commons.room." + t.id()).getAsString();
            assertTrue(names.add(name), "two rooms named " + name);
            assertEquals(name, name.substring(0, 1).toUpperCase() + name.substring(1), "Title Case: " + name);
            assertFalse(e.requires().isEmpty(), t + " needs a fixture");
            assertFalse(e.unlocks().isEmpty(), t + " opens a verb");
            for (RoomCatalog.Requirement r : e.requires()) assertTrue(lang.has("exile_commons.room_need." + r.need()), r.need());
            assertEquals(0, e.score(empty), t + " scores an empty room");
            assertTrue(RoomTypeRules.NEEDS_FIXTURE.contains(t));
            assertEquals(e.requires().size(), RoomTypeNeeds.checks(t, empty).size());
        }
    }

    @Test
    void aSaunaNeedsBothAStoveAndASeat() {
        var seats = Map.of("seat", 2);
        var traits = Map.of("sauna_stove", 1, "sauna_heated", 1, "sauna_steam", 1);
        assertEquals(RoomType.SAUNA, best(room(seats, Set.of(), Map.of(), 0, traits)));
        assertNotEquals(RoomType.SAUNA, best(room(seats, Set.of())));
        assertNotEquals(RoomType.SAUNA, best(room(Map.of(), Set.of(), Map.of(), 0, traits)));
        assertTrue(RoomType.SAUNA.is(RoomType.BATHROOM));
    }

    @Test
    void homesGrowFromTheirParents() {
        assertEquals(RoomType.BEDROOM, best(room(Map.of("bed", 1), Set.of())));
        assertEquals(RoomType.BUNKROOM, best(room(Map.of("bed", 3), Set.of())));
        assertEquals(RoomType.BARRACKS, best(room(Map.of("bed", 3, "weapon_rack", 1), Set.of())));
        assertEquals(RoomType.GUARDHOUSE, RoomType.BARRACKS.parent());
        assertEquals(RoomType.PANTRY, best(room(Map.of("food_storage", 3), Set.of())));
        assertEquals(RoomType.KITCHEN, best(room(Map.of("food_storage", 3, "stove", 1, "counter", 1), Set.of())));
        assertEquals(RoomType.DRESSING_ROOM, best(room(Map.of("wardrobe", 2), Set.of())));
    }

    @Test
    void stationsNameTheirRooms() {
        assertEquals(RoomType.SMOKEHOUSE, best(room(Map.of("stove", 1), Set.of("smoker:smoking_station"))));
        assertEquals(0, RoomCatalog.get(RoomType.SMOKEHOUSE).score(room(Map.of(), Set.of("minecraft:smoker"))));
        assertEquals(0, RoomCatalog.get(RoomType.SMOKEHOUSE).score(room(Map.of(), Set.of("twilightforest:smoker"))));
        assertEquals(0, RoomCatalog.get(RoomType.SMOKEHOUSE).score(room(Map.of("stove", 2), Set.of("smoker:smoking_station"))));
        assertEquals(RoomType.KILN_HOUSE, best(room(Map.of(), Set.of("exile_core:kiln_hatch", "exile_core:clay_forming"))));
        assertEquals(RoomType.SMELTERY, best(room(Map.of(), Set.of("exile_core:crucible", "exile_core:ingot_mould"))));
        assertEquals(RoomType.BREWHOUSE, best(room(Map.of("barrel", 2), Set.of("brewinandchewin:keg"))));
        assertNotEquals(RoomType.BREWHOUSE, best(room(Map.of("barrel", 2, "bar", 1), Set.of("brewinandchewin:keg"))));
        assertEquals(RoomType.OBSERVATORY, best(room(Map.of(), Set.of("ars_nouveau:ritual_brazier"), Map.of("glass", 10), 10,
                Map.of(RoomTraits.workroom("arcana"), 1))));
        assertEquals(RoomType.RITUAL_CHAMBER, best(room(Map.of(), Set.of("ars_nouveau:ritual_brazier"))));
    }

    @Test
    void conditionsRuleRoomsOut() {
        RoomSummary lit = new RoomSummary(40, Map.of(), Map.of(), Map.of(), Set.of("exposure:lightroom"), 12, 0, 1, 0);
        RoomSummary dark = new RoomSummary(40, Map.of(), Map.of(), Map.of(), Set.of("exposure:lightroom"), 3, 0, 1, 0);
        assertEquals(0, RoomCatalog.get(RoomType.DARKROOM).score(lit));
        assertEquals(RoomType.DARKROOM, best(dark));
        Map<String, Integer> vault = new HashMap<>(Map.of("stone_bricks", 60, "iron_door", 2));
        assertEquals(RoomType.STRONGROOM, best(room(Map.of("storage", 3), Set.of(), vault, 0, Map.of())));
        assertEquals(0, RoomCatalog.get(RoomType.STRONGROOM).score(room(Map.of("storage", 3), Set.of(), vault, 2, Map.of())));
        assertEquals(RoomType.HAYLOFT, best(room(Map.of("trough", 4), Set.of())));
        assertEquals(RoomType.HAYLOFT, best(room(Map.of("fodder", 4), Set.of())));   // hay is fodder, not a trough (#3216)
        assertEquals(0, RoomCatalog.get(RoomType.HAYLOFT).score(room(Map.of("trough", 4), Set.of(), Map.of(), 2,
                Map.of(RoomTraits.ANIMAL, 2))));
    }

    @Test
    void faithRooms() {
        assertEquals(RoomType.SHRINE, best(room(Map.of("altar", 1, "candle", 2), Set.of())));
        assertEquals(RoomType.CHAPEL, best(room(Map.of("altar", 1, "seat", 6), Set.of())));
        assertEquals(RoomType.MORTUARY, best(room(Map.of("coffin", 1, "table", 1), Set.of())));
        assertEquals(0, RoomCatalog.get(RoomType.MORTUARY).score(room(Map.of("coffin", 1, "table", 1, "headstone", 1), Set.of())));
        assertEquals(RoomType.CHAPEL, best(room(Map.of("altar", 1, "seat", 4), Set.of())));   // a Shrine Altar serves (#3211)
    }

    /** The six from fitting structures to their rooms (2026-12-10). */
    @Test
    void sixMoreRooms() {
        assertEquals(RoomType.BAKERY, best(room(Map.of("counter", 1, "food_storage", 2), Set.of("bakery:baker_station"))));
        assertEquals(RoomType.TANNERY, best(room(Map.of(), Set.of("twilightforest:canopy_drying_rack", "exile_core:hide_sack"))));
        assertEquals(RoomType.DYE_WORKS, best(room(Map.of(), Set.of("amendments:dye_cauldron", "minecraft:loom"))));
        assertEquals(RoomType.BATHHOUSE, best(room(Map.of("bath", 3, "sink", 1), Set.of())));
        assertEquals(RoomType.BATHROOM, best(room(Map.of("bath", 1, "sink", 1, "toilet", 1), Set.of())));
        RoomSummary hall = new RoomSummary(90, Map.of("rug", 8, "desk", 1), Map.of(), Map.of(), Set.of(), 10, 0, 1, 0);
        assertEquals(RoomType.PRAYER_HALL, best(hall));
        RoomSummary block = new RoomSummary(80, Map.of("bed", 4, "toilet", 2), Map.of(), Map.of("iron_bars", 12), Set.of(), 10, 0, 1, 0);
        assertEquals(RoomType.PRISON_BLOCK, best(block));
        assertEquals(RoomType.CELL, RoomType.PRISON_BLOCK.parent());
    }

    /** The default pick of the themes the structures showed with no room (#3217). */
    @Test
    void bellScriptoriumAndPress() {
        assertEquals(RoomType.BELL_TOWER, best(room(Map.of("lamp", 2), Set.of("minecraft:bell"))));
        assertEquals(0, RoomCatalog.get(RoomType.BELL_TOWER).score(room(Map.of("bed", 1), Set.of("minecraft:bell"))));
        assertEquals(RoomType.SCRIPTORIUM, best(room(Map.of("desk", 2, "shelf", 2), Set.of("ars_nouveau:scribes_table"))));
        assertEquals(RoomType.STUDY, RoomType.SCRIPTORIUM.parent());
        assertEquals(RoomType.SCRIPTORIUM, best(room(Map.of("desk", 3, "rug", 10), Set.of("ars_nouveau:scribes_table"))),
                "a scribe's table makes a room of desks a scriptorium, not a schoolhouse");
        // The Archive (#1428): a lectern among six shelves; fewer shelves is still a study, and no lectern a library.
        assertEquals(RoomType.ARCHIVE, best(room(Map.of("desk", 1, "shelf", 6, "seat", 1), Set.of("minecraft:lectern"))));
        assertTrue(RoomType.ARCHIVE.is(RoomType.LIBRARY) && RoomType.ARCHIVE.is(RoomType.STUDY));
        assertEquals(RoomType.STUDY, best(room(Map.of("desk", 1, "shelf", 3), Set.of("minecraft:lectern"))));
        assertEquals(RoomType.LIBRARY, best(room(Map.of("shelf", 8, "seat", 2), Set.of())));
        assertEquals(RoomType.PRESS_HOUSE, best(room(Map.of("barrel", 2), Set.of("vinery:apple_press"))));
        assertEquals(0, RoomCatalog.get(RoomType.PRESS_HOUSE).score(room(Map.of(), Set.of("minecraft:stone_pressure_plate"))));
    }

    /** Ian's #3217 pick: a mess hall cooks where it seats, a fisher's hut keeps the traps, a bathhouse can be a hot pool. */
    @Test
    void messHallFishersHutAndHotBaths() {
        assertEquals(RoomType.MESS_HALL, best(room(Map.of("table", 2, "seat", 6, "stove", 1), Set.of())));
        assertEquals(RoomType.MESS_HALL, best(room(Map.of("table", 3, "seat", 8, "pot", 1, "tableware", 2), Set.of())));
        assertEquals(RoomType.DINING_ROOM, RoomType.MESS_HALL.parent());
        assertEquals(RoomType.DINING_ROOM, best(room(Map.of("table", 2, "seat", 6, "tableware", 2), Set.of())),
                "seats alone make no mess hall: it needs a cooking station");
        assertEquals(RoomType.KITCHEN, best(room(Map.of("table", 1, "seat", 2, "stove", 1, "counter", 2), Set.of())),
                "a kitchen with a table and two chairs stays a kitchen");
        assertEquals(0, RoomCatalog.get(RoomType.MESS_HALL).score(room(Map.of("table", 2, "seat", 6, "stove", 1, "bar", 1), Set.of())));
        assertEquals(RoomType.FISHERS_HUT, best(room(Map.of("fish_mount", 1), Set.of("crabbersdelight:crab_trap"))));
        assertEquals(RoomType.FARMHOUSE, RoomType.FISHERS_HUT.parent());
        assertEquals(0, RoomCatalog.get(RoomType.FISHERS_HUT).score(room(Map.of("bed", 1), Set.of("crabbersdelight:crab_trap"))));
        RoomSummary onsen = room(Map.of("sink", 2), Set.of(), Map.of("magma_block", 2, "cobblestone", 60), 2, Map.of());
        assertEquals(RoomType.BATHHOUSE, best(onsen), "basins by a pool over magma: a hamam or onsen");
        RoomSummary forge = room(Map.of("anvil", 1), Set.of(), Map.of("magma_block", 4, "cobblestone", 60), 2, Map.of());
        assertEquals(0, RoomCatalog.get(RoomType.BATHHOUSE).score(forge), "a magma floor with no basins is no bath");
    }

    /** Live critters kept among plants (#1181): three kept and a plant make a terrarium; a big room stays a menagerie. */
    @Test
    void terrarium() {
        Map<String, Integer> kept = Map.of(RoomTraits.KEPT, 3);
        RoomSummary jars = room(Map.of("plant", 1), Set.of("supplementaries:jar"), Map.of("oak_planks", 60), 2, kept);
        assertEquals(RoomType.TERRARIUM, best(jars));
        RoomSummary cages = room(Map.of("plant", 2), Set.of("supplementaries:cage"), Map.of("oak_planks", 60), 2, kept);
        assertEquals(RoomType.TERRARIUM, best(cages));   // the menagerie steps aside for its own kind
        assertEquals(RoomType.MENAGERIE, RoomType.TERRARIUM.parent());
        RoomSummary two = room(Map.of("plant", 1), Set.of("supplementaries:jar"), Map.of("oak_planks", 60), 2,
                Map.of(RoomTraits.KEPT, 2));
        assertEquals(0, RoomCatalog.get(RoomType.TERRARIUM).score(two));
        RoomSummary bare = room(Map.of(), Set.of("supplementaries:jar"), Map.of("oak_planks", 60), 2, kept);
        assertEquals(0, RoomCatalog.get(RoomType.TERRARIUM).score(bare));   // no plant
        RoomSummary hall = new RoomSummary(120, Map.of("plant", 2), Map.of(), Map.of(), Set.of("supplementaries:cage"), 12, 2, 1, 0)
                .withTraits(kept);
        assertEquals(RoomType.MENAGERIE, best(hall));
        RoomSummary cot = room(Map.of("plant", 1, "bed", 1), Set.of("supplementaries:jar"), Map.of("oak_planks", 60), 2, kept);
        assertEquals(RoomType.BEDROOM, best(cot));   // a jar by the cot keeps the bedroom a bedroom
    }
}
