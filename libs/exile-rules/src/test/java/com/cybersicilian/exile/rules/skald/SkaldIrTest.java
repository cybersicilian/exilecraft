package com.cybersicilian.exile.rules.skald;

import com.cybersicilian.exile.rules.judge.Json;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1970 (Skald P1): the compiler's IR JSON reads into the Java records and writes back equal. The files are what
 * {@code bun src/cli.ts build} writes for the samples; {@code tools/skald/test/compile.test.ts} keeps them current.
 */
class SkaldIrTest {
    static final Path SAMPLES = Path.of("../../tools/skald/samples");

    private static String text(String name) {
        try {
            return Files.readString(SAMPLES.resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A JSON value with every whole number a Long and every object's keys in order, so a value the reader parsed
     * (numbers as doubles) compares with one the codec wrote (numbers as ints), whatever order the keys came in.
     */
    private static Object plain(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new TreeMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) out.put((String) e.getKey(), plain(e.getValue()));
            return out;
        }
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            for (Object x : l) out.add(plain(x));
            return out;
        }
        if (v instanceof Number n) {
            assertEquals(n.doubleValue(), (double) n.longValue(), "the IR holds whole numbers only");
            return n.longValue();
        }
        return v;
    }

    private static void roundTrips(String name) {
        Object json = Json.parse(text(name));
        SkaldIr.File file = SkaldIr.fromJsonTree(json);
        assertEquals(plain(json), plain(SkaldIr.toJsonTree(file)), name + " written back");
        // And through text: what is written reads to the same records.
        assertEquals(file, SkaldIr.read(SkaldIr.write(file)), name + " read again");
    }

    @Test
    void theSampleRoundTrips() {
        roundTrips("heirlooms.ir.json");
        roundTrips("delve.ir.json");
        roundTrips("frostmarch.patch.ir.json");
        roundTrips("conds.ir.json");
        roundTrips("reach.patch.ir.json");
        roundTrips("thaw.patch.ir.json");
    }

    @Test
    void theSampleReadsAsItsTables() {
        SkaldIr.Package p = assertInstanceOf(SkaldIr.Package.class, SkaldIr.read(text("heirlooms.ir.json")));
        assertEquals(SkaldIr.SCHEMA, p.schema());
        assertEquals("exile.heirlooms", p.name());
        assertEquals(List.of("exile.realm"), p.uses());
        assertEquals(List.of("lost_heirloom", "taken_heirloom"), p.quests().stream().map(SkaldIr.Quest::name).toList());
        SkaldIr.Quest lost = p.quests().get(0);
        assertEquals(List.of("lead", "HEIRLOOM_LOST"), lost.on());
        assertEquals(Optional.of(12), lost.lapseDays());
        assertEquals(List.of("home", "site"),
                lost.cast().stream().filter(SkaldIr.Role::optional).map(SkaldIr.Role::name).toList());
        // The flow is the two beats, then a choice over the two endings.
        assertEquals(new SkaldIr.Flow.Beat(0, new SkaldIr.Flow.Beat(1,
                new SkaldIr.Flow.Choice(new SkaldIr.Flow.Ending(0), new SkaldIr.Flow.Ending(1)))), lost.flow());
        assertEquals(List.of("lost_heirloom/return", "lost_heirloom/keep", "taken_heirloom/steal", "taken_heirloom/ransom"),
                p.endings().stream().map(SkaldIr.EndingRow::path).toList());
        // The trigger: two `when` lines as one condition over interned facts, and its limit.
        SkaldIr.Trigger t = p.triggers().get(0);
        assertEquals(Optional.of(new SkaldIr.Limit(Optional.of("town"), 1, Optional.of("year"))), t.limit());
        SkaldIr.CondRow when = p.conds().get(t.when().orElseThrow());
        assertEquals(new SkaldIr.Cond.All(new SkaldIr.Cond.Fact(2), new SkaldIr.Cond.Not(new SkaldIr.Cond.Fact(3))), when.cond());
        assertEquals(new SkaldIr.FactRow(2, List.of("town.fed", "town"), Optional.of("<"), Optional.of("600")), p.facts().get(2));
        assertEquals(new SkaldIr.FactRow(3, List.of("town.player", "town"), Optional.empty(), Optional.empty()), p.facts().get(3));
        // Every named part points at a row its table has.
        for (Map.Entry<String, SkaldIr.Part> e : p.parts().entrySet()) {
            int rows = switch (e.getValue().table()) {
                case "quests" -> p.quests().size();
                case "beats" -> p.beats().size();
                case "endings" -> p.endings().size();
                case "steps" -> p.steps().size();
                case "triggers" -> p.triggers().size();
                default -> throw new AssertionError("no table " + e.getValue().table());
            };
            assertTrue(e.getValue().id() >= 0 && e.getValue().id() < rows, e.getKey());
        }
        assertEquals(new SkaldIr.Part("quests", 0), p.parts().get("lost_heirloom/lapse"));
    }

    @Test
    void thePatchReadsAsItsOps() {
        SkaldIr.Patch patch = assertInstanceOf(SkaldIr.Patch.class, SkaldIr.read(text("frostmarch.patch.ir.json")));
        assertEquals("exile.heirlooms", patch.target());
        assertEquals(new SkaldIr.Context("culture", "frostmarch"), patch.context());
        assertEquals(List.of("set", "set", "disable"), patch.ops().stream().map(SkaldIr.Op::op).toList());
        assertEquals(Optional.empty(), patch.ops().get(2).value());
    }

    @Test
    void whatIsNotAnIrFileIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> SkaldIr.read("[]"));
        assertThrows(IllegalArgumentException.class, () -> SkaldIr.read("{\"$\":\"quest\",\"schema\":\"skald.ir/0\"}"));
        assertThrows(IllegalArgumentException.class, () -> SkaldIr.read(text("heirlooms.ir.json").replace("skald.ir/0", "skald.ir/9")));
        assertThrows(IllegalArgumentException.class, () -> SkaldIr.read(text("heirlooms.ir.json").replace("\"$\": \"Not\"", "\"$\": \"Never\"")));
    }
}
