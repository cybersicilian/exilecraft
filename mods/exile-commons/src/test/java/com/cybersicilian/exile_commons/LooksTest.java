package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.TownNames;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Townsfolk looks (the generated tables), the day plan, the watch, and the names of towns founded from villages. */
class LooksTest {
    private static final String LOOKS = "exile_looks", KIT = "exile_appearance";
    private static final Path MODS = Path.of("..");

    /** Every table of a kind in our mods, as the game finds them. */
    private static List<JsonObject> tables(String kind) throws Exception {
        List<JsonObject> out = new ArrayList<>();
        for (String mod : List.of("exile_core", "exile_commons", "exile_legends", "exile_frontier")) {
            Path dir = assets(mod).resolve(kind);
            if (!Files.isDirectory(dir)) continue;
            try (var files = Files.list(dir)) {
                for (Path f : files.sorted().toList()) out.add(JsonParser.parseString(Files.readString(f)).getAsJsonObject());
            }
        }
        return out;
    }

    private static Path assets(String mod) {
        return MODS.resolve(mod.replace('_', '-') + "/src/main/resources/assets/" + mod);
    }

    private static Looks looks() throws Exception {
        Looks all = Looks.EMPTY;
        for (JsonObject o : tables(LOOKS)) all = all.merge(Looks.parse(o));
        return all;
    }

    /** As much of the look kit as casting and layering ask of it. */
    private static LookKit kit() throws Exception {
        LookKit all = LookKit.EMPTY;
        for (JsonObject o : tables(KIT)) {
            Map<String, List<LookKit.Swatch>> palettes = new HashMap<>();
            if (o.has("palettes")) o.getAsJsonObject("palettes").asMap().forEach((id, colours) -> palettes.put(id, list(colours,
                    c -> new LookKit.Swatch(text(c, "id"), "", 0, 0, c.has("common")))));
            all = all.merge(new LookKit(
                    list(o.get("tones"), t -> new LookKit.Tone(text(t, "id"), "", 0, 0, strings(t, "species"), strings(t, "eyes"), text(t, "body"))),
                    palettes,
                    list(o.get("slots"), s -> new LookKit.Slot(text(s, "id"), "", text(s, "palette"), text(s, "follows"), s.has("required"),
                            s.get("slender").getAsInt(), s.get("broad").getAsInt(), s.get("z").getAsInt(), "")),
                    list(o.get("parts"), p -> new LookKit.Part(text(p, "id"), "", text(p, "slot"), strings(p, "species"), layers(p),
                            p.has("shape") ? new LookKit.Shape(text(p.getAsJsonObject("shape"), "id"), layers(p.getAsJsonObject("shape"))) : null)),
                    text(o, "iris")));
        }
        return all;
    }

    private static List<LookKit.PartLayer> layers(JsonObject o) {
        return list(o.get("layers"), l -> new LookKit.PartLayer(text(l, "texture"), l.has("slim") ? text(l, "slim") : text(l, "texture"),
                LookKit.Tint.valueOf(text(l, "tint").toUpperCase(Locale.ROOT))));
    }

    private static String text(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : ""; }

    private static List<String> strings(JsonObject o, String key) {
        return o.has(key) ? o.getAsJsonArray(key).asList().stream().map(JsonElement::getAsString).toList() : List.of();
    }

    private static <T> List<T> list(JsonElement array, Function<JsonObject, T> read) {
        return array == null ? List.of() : array.getAsJsonArray().asList().stream().map(e -> read.apply(e.getAsJsonObject())).toList();
    }

    private static List<UUID> crowd() {
        Random r = new Random(7);
        return IntStream.range(0, 400).mapToObj(i -> new UUID(r.nextLong(), r.nextLong())).toList();
    }

    private static boolean wears(Looks.Look look, String garment) {
        return look.wears().stream().anyMatch(g -> g.shape().endsWith("/" + garment));
    }

    @Test
    void aPersonAlwaysLooksTheSameAndTheirBuildMatchesTheirSex() throws Exception {
        Looks looks = looks();
        LookKit kit = kit();
        Set<String> hair = new HashSet<>();
        int female = 0;
        for (UUID id : crowd()) {
            Looks.Who who = Looks.Who.grown(id, "farmer", "");
            Looks.Look a = looks.pick(kit, who);
            assertEquals(a, looks.pick(kit, who));
            assertEquals(Looks.female(id), a.body().slender());
            assertEquals("farmer", a.body().pick("outfit").part());
            assertTrue(kit.layers(a.body()).orElseThrow().base().contains(a.body().slender() ? "_female" : "_male"));
            assertTrue(a.crowned(), "a farmer wears a straw hat");
            hair.add(a.body().pick("hair").part());
            if (a.body().slender()) {
                female++;
                assertTrue(a.body().pick("beard").isNone(), "no beards on women");
            }
            assertTrue(looks.pick(kit, new Looks.Who(id, false, true, Looks.HUMAN, "", "", "")).body().pick("beard").isNone(), "nor children");
        }
        assertTrue(female > 150 && female < 250, "about half are women: " + female);
        assertTrue(hair.size() > 20, "a crowd is not a uniform: " + hair);
    }

    @Test
    void commonFolkWearCommonClothesAndUnknownTradesFallBackToThem() throws Exception {
        Looks looks = looks();
        LookKit kit = kit();
        UUID id = UUID.randomUUID();
        assertTrue(looks.pick(kit, Looks.Who.grown(id, "", "")).body().pick("outfit").part().startsWith("commoner_"));
        assertEquals(looks.pick(kit, Looks.Who.grown(id, "", "")), looks.pick(kit, Looks.Who.grown(id, "no_such_trade", "")));
        assertEquals("smith", looks.pick(kit, Looks.Who.grown(id, "smith", "")).body().pick("outfit").part());
        assertTrue(crowd().stream().map(i -> looks.pick(kit, Looks.Who.grown(i, "", "")).wears()).distinct().count() > 30);
    }

    @Test
    void villageTypesAddTheirAccentWhereATradeLeavesRoomAndPlainsVillagesNone() throws Exception {
        Looks looks = looks();
        LookKit kit = kit();
        UUID id = UUID.randomUUID();
        Looks.Look plain = looks.pick(kit, Looks.Who.grown(id, "smith", "plains")), desert = looks.pick(kit, Looks.Who.grown(id, "smith", "desert"));
        assertEquals(List.of(), plain.wears());
        assertTrue(wears(desert, "headscarf"));
        assertEquals(plain.body(), desert.body(), "the accent goes over the trade's outfit, never instead of it");
        assertTrue(wears(looks.pick(kit, Looks.Who.grown(id, "farmer", "snow")), "fur_mantle"));
        assertTrue(wears(looks.pick(kit, Looks.Who.grown(id, "smith", "savanna")), "wide_brim"));
        Looks.Look miner = looks.pick(kit, Looks.Who.grown(id, "miner", "desert"));
        assertTrue(wears(miner, "lamp_helmet") && !wears(miner, "headscarf"), "a trade's own hat stays on");
    }

    @Test
    void specialistsLookLikeNobodyElse() throws Exception {
        Looks looks = looks();
        LookKit kit = kit();
        Set<Object> bodies = new HashSet<>();
        try (var files = Files.list(MODS.resolve("exile-frontier/src/main/resources/data/exile_frontier/exile/townsfolk"))) {
            for (Path f : files.toList()) {
                String id = "exile_frontier:" + f.getFileName().toString().replace(".json", "");
                boolean slim = JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("slim").getAsBoolean();
                assertTrue(looks.people().containsKey(id), id + " has a look of their own");
                Looks.Look look = looks.pick(kit, new Looks.Who(UUID.randomUUID(), slim, false, Looks.HUMAN, id, "farmer", "desert"));
                assertEquals(slim, look.body().slender());
                assertTrue(kit.layers(look.body()).isPresent(), id);
                look.body().picks().forEach((slot, pick) -> assertTrue(kit.part(slot, pick.part()).isPresent(), id + " " + slot + " " + pick));
                assertFalse(wears(look, "headscarf"), "no village's accent");
                bodies.add(look.body());
            }
        }
        assertEquals(looks.people().size(), bodies.size());
    }

    @Test
    void whatTheTablesNameIsThere() throws Exception {
        Looks looks = looks();
        LookKit kit = kit();
        looks.casting().tones().keySet().forEach(t -> assertTrue(kit.tone(t).isPresent(), t));
        looks.casting().slots().forEach((slot, cast) -> {
            cast.parts().keySet().forEach(p -> assertTrue(kit.part(slot, p).isPresent(), slot + "/" + p));
            String palette = kit.slots().stream().filter(s -> s.id().equals(slot)).findFirst().orElseThrow().palette();
            Set<String> colours = kit.palette(palette).stream().map(LookKit.Swatch::id).collect(Collectors.toSet());
            assertTrue(colours.containsAll(cast.colours().keySet()), slot + " " + cast.colours());
        });
        looks.roles().forEach((role, r) -> r.outfits().forEach(o -> assertTrue(kit.part("outfit", o.part()).isPresent(), role + " " + o)));
        for (String trade : List.of("farmer", "fisher", "shepherd", "butcher", "tailor", "cartographer", "cleric", "fletcher", "toolsmith",
                "armorer", "weaponsmith", "mason", "scribe", "guard", "merchant", "refugee", "pilgrim")) {
            assertTrue(looks.roles().containsKey(trade), trade);
        }
        Set<String> shapes = new HashSet<>();
        for (String mod : List.of("exile_core", "exile_commons")) {
            try (var files = Files.list(assets(mod).resolve("exile_shapes"))) {
                for (Path f : files.toList()) JsonParser.parseString(Files.readString(f)).getAsJsonObject().keySet().forEach(k -> shapes.add(mod + ":" + k));
            }
        }
        Stream.of(looks.roles().values().stream().map(Looks.Role::wears), looks.accents().values().stream(),
                        looks.people().values().stream().map(Looks.Person::wears)).flatMap(x -> x).flatMap(w -> w.values().stream())
                .flatMap(List::stream).filter(g -> !g.shape().isEmpty()).forEach(g -> {
                    assertTrue(shapes.contains(g.shape()), g.shape());
                    Stream.concat(g.wide().over().stream(), g.slim().over().stream()).forEach(l -> assertTrue(there(l.texture()), l.texture()));
                });
        for (LookKit.Part p : kit.parts()) p.layers().forEach(l -> assertTrue(there(l.texture()) && there(l.slim()), l.texture()));
    }

    private static boolean there(String texture) {
        String[] id = texture.split(":");
        return Files.isRegularFile(assets(id[0]).resolve(id[1]));
    }

    @Test
    void tablesMergeSoAnotherModCanAddOutfits() throws Exception {
        Looks more = Looks.parse(JsonParser.parseString(
                "{\"roles\": {\"hermit\": {\"outfits\": [{\"part\": \"rags\"}]}}}").getAsJsonObject());
        Looks merged = looks().merge(more);
        assertEquals("rags", merged.pick(kit(), Looks.Who.grown(UUID.randomUUID(), "hermit", "")).body().pick("outfit").part());
        assertEquals(looks().casting(), merged.casting());
    }

    @Test
    void theDayRunsWorkThenMarketThenBed() {
        assertEquals(DayPlan.Phase.WORK, DayPlan.at(4000, 0));
        assertEquals(DayPlan.Phase.MARKET, DayPlan.at(10000, 0));
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(18000, 0));
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(18000 + 24000 * 5, 0));
        assertEquals(DayPlan.Phase.WAKE, DayPlan.at(500, 0));
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(12400, -200), "an early sleeper is abed before the bell");
        Set<Integer> offsets = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            int o = DayPlan.offset(UUID.randomUUID());
            assertTrue(Math.abs(o) <= DayPlan.MAX_OFFSET);
            offsets.add(o);
        }
        assertTrue(offsets.size() > 30, "people keep different hours");
    }

    @Test
    void foundedTownsGetFreshSettlerNames() {
        // Exile Core's Settler place names (docs/naming.md), as its jar carries them in game.
        Peoples peoples = Peoples.load(Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming"));
        List<String> taken = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            String name = TownNames.pick(peoples, i * 31L, taken);
            assertFalse(taken.contains(name), name);
            assertTrue(Character.isUpperCase(name.charAt(0)));
            assertFalse(name.startsWith("New "), "ran out of fresh names at " + i + ": " + name);
            taken.add(name);
        }
        assertEquals(TownNames.pick(peoples, 42, List.of()), TownNames.pick(peoples, 42, List.of()));
        assertNotEquals(TownNames.pick(peoples, 42, List.of()), TownNames.pick(peoples, 43, List.of()));
        // Without naming data the town is still named; a name already taken is made new.
        assertEquals("Newstead", TownNames.pick(Peoples.EMPTY, 7, List.of()));
        assertEquals("New Newstead", TownNames.pick(Peoples.EMPTY, 7, List.of("newstead")));
        assertEquals("New Newstead 2", TownNames.pick(Peoples.EMPTY, 7, List.of("Newstead", "New Newstead")));
    }

    @Test
    void townsKeepAWatchDraftingTheJoblessFirst() {
        assertEquals(0, Duties.guardsWanted(3, 0));
        assertEquals(1, Duties.guardsWanted(4, 0));
        assertEquals(2, Duties.guardsWanted(16, 0));
        assertEquals(3, Duties.guardsWanted(4, 1));
        Settlement s = new Settlement(UUID.randomUUID(), "Watch", 0);
        for (int i = 0; i < 9; i++) {
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = i < 8 ? "farmer" : null;
            s.people.add(p);
        }
        s.keepWatch();
        assertEquals(1, s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count());
        assertEquals(Duties.GUARD, s.people.get(8).profession, "the jobless one takes the watch");
        s.rooms.put(RoomType.GUARDHOUSE, 1);
        s.keepWatch();
        assertEquals(3, s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count());
        s.rooms.remove(RoomType.GUARDHOUSE);
        s.keepWatch();
        assertEquals(1, s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count(), "stood down");
    }

    @Test
    void guardPostsDraftGuardsButNeverMoreThanAThirdOfTheTown() {
        assertEquals(2, Duties.guardsWanted(16, 0, 0), "no posts: the usual watch");
        assertEquals(4, Duties.guardsWanted(16, 0, 4), "every post wants a guard");
        assertEquals(5, Duties.guardsWanted(16, 0, 9), "but a town of 16 drafts at most 5");
        Settlement s = new Settlement(UUID.randomUUID(), "Posts", 0);
        double bare = s.safetyWithGuards();
        s.postsManned = 2;
        assertEquals(bare + 2 * Settlement.SAFETY_PER_POST, s.safetyWithGuards(), 1e-9, "manned posts make the town feel safer");
    }
}
