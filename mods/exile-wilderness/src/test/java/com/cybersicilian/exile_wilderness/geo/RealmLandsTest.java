package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A whole seed's map as the realm history's lands, and the shipped peoples' three centuries over it. */
class RealmLandsTest {
    private static final Path REALM = Path.of("../exile-legends/src/main/resources/data/exile_legends/legends/realm");
    private static final Path NAMING = Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming");
    private static final long SEED = 2027L;
    private static final int REACH = 10_000;

    @Test
    void aSeedsMapIsOneMapOfLandsAndThePeoplesMakeThreeCenturiesOverIt() throws IOException {
        LandSurvey survey = survey();
        Set<String> names = new HashSet<>();
        for (Land l : survey.lands()) {
            assertEquals(l, survey.lands().get(l.id().v()), "a land is at its own number");
            assertTrue(names.add(l.name()), "one name each: " + l.name());
            assertEquals(l.freeSites().size(), survey.slots().get(l.id().v()).size(), l.name());
            assertTrue(!l.freeSites().isEmpty() && l.capacity() > 0, l.name());
            for (Land.Link k : l.links()) {
                assertTrue(survey.lands().get(k.to().v()).links().stream().anyMatch(b -> b.to().equals(l.id())), "one-way link of " + l.name());
            }
        }
        assertEquals(survey.lands().size(), reached(survey.lands()), "every land can be reached");

        List<People> peoples = new ArrayList<>();
        try (Stream<Path> files = Files.list(REALM.resolve("peoples"))) {
            for (Path p : files.sorted().toList()) {
                peoples.add(People.read(Json.parse(Files.readString(p))));
            }
        }
        Prehistory.Ages ages = Prehistory.Ages.read(Json.parse(Files.readString(REALM.resolve("ages.json"))));
        SimService.Spec spec = Prehistory.spec(SEED, survey, peoples, Peoples.load(NAMING), ages);
        RealmState first = Prehistory.genesis(spec);
        List<SimService.Past> past = new ArrayList<>();
        History.Outcome out = History.run(first, Genesis.world(spec.lands(), first, spec.config()), spec.config(),
                ages.before() + ages.after(), (r, w) -> past.add(new SimService.Past(r.baseTurn(), r.events())));
        Prehistory.Teller teller = new Prehistory.Teller(spec, out.state().sites(), survey, ages, Reckonings.FALL);
        List<Prehistory.Line> told = past.stream().flatMap(p -> teller.tell(p).stream()).toList();
        Map<String, Integer> kinds = new TreeMap<>();
        told.forEach(l -> kinds.merge(l.kind(), 1, Integer::sum));
        System.out.printf("Realm history, seed %d: %d sites at its start and %d at its end, %d events, %d told %s%n", SEED,
                first.sites().size(), out.state().sites().size(), past.stream().mapToInt(p -> p.events().size()).sum(),
                told.size(), kinds);
        told.stream().limit(8).forEach(l -> System.out.println("  " + l));
        told.stream().skip(Math.max(0, told.size() - 8)).forEach(l -> System.out.println("  " + l));
        assertTrue(told.size() > 100, "lines: " + told.size());
        for (int i = 1; i < told.size(); i++) {
            assertTrue(told.get(i).day() >= told.get(i - 1).day(), "in order: " + told.get(i));
        }
        told.forEach(l -> assertFalse(l.text().isBlank() || l.text().contains("null"), l.toString()));
    }

    private static LandSurvey survey() {
        SeededWorld world = SeededWorld.of(SEED);
        long t0 = System.nanoTime();
        LandSurvey s = RealmLands.survey(world.geography, REACH);
        System.out.printf("Realm lands, seed %d: %d lands in %,d ms, %d links, %d people fed, %d free sites%n", SEED,
                s.lands().size(), (System.nanoTime() - t0) / 1_000_000, s.lands().stream().mapToInt(l -> l.links().size()).sum(),
                s.lands().stream().mapToInt(Land::capacity).sum(), s.lands().stream().mapToInt(l -> l.freeSites().size()).sum());
        return s;
    }

    private static int reached(List<Land> lands) {
        Set<Integer> in = new HashSet<>(Set.of(0));
        List<Integer> todo = new ArrayList<>(List.of(0));
        while (!todo.isEmpty()) {
            for (Land.Link l : lands.get(todo.removeLast()).links()) {
                if (in.add(l.to().v())) {
                    todo.add(l.to().v());
                }
            }
        }
        return in.size();
    }
}
