package com.cybersicilian.exile.rules.skald;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.skald.SkaldEval.Tri;
import com.cybersicilian.exile.rules.skald.gen.Packages;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1722 (Skald P3 and P5): the vector corpus. {@code skald_vectors.json} is written by the compiler
 * ({@code cd tools/skald && bun src/cli.ts gen}), whose answers are the Curve module's; here the Java interpreter
 * ({@link SkaldEval}, {@link SkaldRun}), the Java patches ({@link SkaldPatches}) and the generated Java conditions
 * answer the same cases and must agree.
 */
class SkaldVectorsTest {
    private static final Path SKALD = Path.of("../../tools/skald");
    private static final Map<String, Object> CORPUS = corpus();
    private static final Map<String, SkaldIr.Package> PACKAGES = packages();

    @SuppressWarnings("unchecked")
    private static Map<String, Object> corpus() {
        try (InputStream in = SkaldVectorsTest.class.getResourceAsStream("/skald_vectors.json")) {
            assertNotNull(in, "skald_vectors.json is on the test classpath");
            return (Map<String, Object>) Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, SkaldIr.Package> packages() {
        Map<String, SkaldIr.Package> out = new HashMap<>();
        for (String file : List.of("samples/heirlooms.ir.json", "samples/delve.ir.json", "samples/conds.ir.json",
                "packages/recovery.ir.json", "packages/seasons.ir.json")) {
            try {
                SkaldIr.Package p = (SkaldIr.Package) SkaldIr.read(Files.readString(SKALD.resolve(file)));
                out.put(p.name(), p);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> cases(String table) {
        return (List<Map<String, Object>>) CORPUS.get(table);
    }

    private static int whole(Object n) {
        return ((Number) n).intValue();
    }

    private static SkaldIr.Package pkg(Object name) {
        SkaldIr.Package p = PACKAGES.get((String) name);
        assertNotNull(p, "the corpus names package " + name);
        return p;
    }

    @Test
    void theCorpusIsOfThisSchema() {
        assertEquals("skald.vectors/0", CORPUS.get("schema"));
        assertTrue(cases("conds").size() > 100, "conditions");
        assertTrue(cases("runs").size() >= 10, "plays");
    }

    /** Every condition under every listed answer to its facts: the interpreter, and for the pack's own packages the compiled Java. */
    @Test
    void conditionsAnswerAsCurveDoes() {
        Map<String, Packages.Built> built = new HashMap<>();
        for (Packages.Built b : Packages.ALL) built.put(b.ir().name(), b);
        int compiled = 0;
        for (Map<String, Object> c : cases("conds")) {
            SkaldIr.Package p = pkg(c.get("package"));
            int id = whole(c.get("cond"));
            Map<?, ?> known = (Map<?, ?>) c.get("facts");
            SkaldEval.Facts facts = f -> {
                Object v = known.get(String.valueOf(f));
                return v == null ? Tri.DUNNO : Tri.curve((String) v);
            };
            Tri want = Tri.curve((String) c.get("answer"));
            String what = p.name() + " condition " + id + " under " + known;
            assertEquals(want, SkaldEval.eval(p.conds().get(id).cond(), facts), what);
            Packages.Built b = built.get(p.name());
            if (b != null) {
                assertEquals(want, b.conds().get(id).eval(facts), what + " (compiled)");
                compiled++;
            }
        }
        assertTrue(compiled > 0, "a generated package's conditions are in the corpus");
    }

    @Test
    void theGeneratedPackagesAreTheirIrFiles() {
        for (Packages.Built b : Packages.ALL) {
            assertEquals(pkg(b.ir().name()), b.ir(), b.ir().name() + ": the generated constants against its IR file");
            assertEquals(b.ir().conds().size(), b.conds().size(), b.ir().name() + ": a compiled condition a row");
        }
    }

    @Test
    void flowsCountTheirEndings() {
        for (Map<String, Object> c : cases("flows")) {
            SkaldIr.Package p = pkg(c.get("package"));
            SkaldIr.Quest q = p.quests().stream().filter(x -> x.name().equals(c.get("quest"))).findFirst().orElseThrow();
            assertEquals(whole(c.get("ends")), SkaldEval.ends(q.flow()), q.name());
            assertEquals(q.flow(), SkaldEval.flowOf(q.beats(), q.endings()), q.name() + ": the flow rebuilt from its rows");
        }
    }

    @Test
    void overlaysPickAsCurveDoes() {
        for (Map<String, Object> c : cases("overs")) {
            List<SkaldEval.Set> over = new ArrayList<>();
            for (Object s : (List<?>) c.get("sets")) {
                List<?> kv = (List<?>) s;
                over.add(new SkaldEval.Set(whole(kv.get(0)), ((Number) kv.get(1)).longValue()));
            }
            assertEquals(((Number) c.get("answer")).longValue(),
                    SkaldEval.patchAsk(over, ((Number) c.get("base")).longValue(), whole(c.get("k"))), String.valueOf(c));
        }
    }

    @SuppressWarnings("unchecked")
    private static SkaldRun.MapWorld world(Object json) {
        Map<String, Object> w = (Map<String, Object>) json;
        Map<String, Object> facts = w.get("facts") == null ? Map.of() : (Map<String, Object>) w.get("facts");
        Map<String, String> cast = new HashMap<>();
        if (w.get("cast") != null) ((Map<String, Object>) w.get("cast")).forEach((k, v) -> cast.put(k, (String) v));
        Map<String, String> scope = new HashMap<>();
        if (w.get("scope") != null) ((Map<String, Object>) w.get("scope")).forEach((k, v) -> scope.put(k, (String) v));
        return new SkaldRun.MapWorld(facts, cast, Optional.ofNullable((String) w.get("tenor")), scope);
    }

    @Test
    void playsGoAsTheCompilerPlaysThem() {
        for (Map<String, Object> c : cases("runs")) {
            List<SkaldRun.Action> script = new ArrayList<>();
            for (Object a : (List<?>) c.get("script")) {
                Map<?, ?> act = (Map<?, ?>) a;
                script.add(act.containsKey("wait") ? new SkaldRun.Action.Wait(whole(act.get("wait")))
                        : new SkaldRun.Action.Act((String) act.get("do"), (String) act.get("target")));
            }
            SkaldRun.Run run = SkaldRun.simulate(pkg(c.get("package")), (String) c.get("quest"), world(c.get("world")),
                    script);
            String what = c.get("package") + " " + c.get("quest") + " in " + c.get("world");
            assertEquals(c.get("log"), run.log(), what);
            assertEquals(c.get("state"), run.state().name().toLowerCase(), what);
            assertEquals(whole(c.get("day")), run.day(), what);
            assertEquals(Optional.ofNullable((String) c.get("road")), run.road(), what);
        }
    }

    /** L9: a {@code once} trigger fires once, and a count per period holds, per scope. */
    @Test
    void triggersFireAndHoldAsTheCompilerFiresThem() {
        for (Map<String, Object> c : cases("fires")) {
            SkaldRun.Fired fired = new SkaldRun.Fired();
            List<?> days = (List<?>) c.get("days");
            List<?> logs = (List<?>) c.get("logs");
            List<String> event = new ArrayList<>();
            for (Object w : (List<?>) c.get("event")) event.add((String) w);
            for (int i = 0; i < days.size(); i++) {
                assertEquals(logs.get(i), SkaldRun.fire(pkg(c.get("package")), event, world(c.get("world")),
                        whole(days.get(i)), fired), c.get("package") + " day " + days.get(i));
            }
        }
    }

    /** A JSON value with whole numbers as longs and keys in order, so parsed and written values compare. */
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
        return v instanceof Number n ? (Object) n.longValue() : v;
    }

    /** L6 and L8: patches resolve the same whatever order they come in; a tie is a conflict; the result is the compiler's. */
    @Test
    @SuppressWarnings("unchecked")
    void patchesResolveAsTheCompilerResolvesThem() {
        for (Map<String, Object> c : cases("patches")) {
            String name = (String) c.get("name");
            List<SkaldPatches.Source> patches = new ArrayList<>();
            for (Object p : (List<?>) c.get("patches")) {
                Map<String, Object> src = (Map<String, Object>) p;
                patches.add(new SkaldPatches.Source((String) src.get("file"),
                        (SkaldIr.Patch) SkaldIr.fromJsonTree(src.get("patch"))));
            }
            Map<String, String> context = new HashMap<>();
            ((Map<String, Object>) c.get("context")).forEach((k, v) -> context.put(k, (String) v));
            SkaldPatches.Resolved r = SkaldPatches.resolve(pkg(c.get("base")), patches, context);
            Object stopped = c.get("stopped");
            if (stopped == null) {
                assertTrue(r.problems().isEmpty(), name + ": " + r.problems());
                assertEquals(c.get("applied"), r.applied(), name);
                Map<String, Object> want = new TreeMap<>((Map<String, Object>) plain(c.get("result")));
                Map<String, Object> got = new TreeMap<>((Map<String, Object>) plain(SkaldIr.toJsonTree(r.ir().orElseThrow())));
                want.remove("hash");
                got.remove("hash");
                assertEquals(want, got, name);
                assertEquals(List.of(), SkaldPatches.holds(r.ir().orElseThrow()), name);
            } else if (stopped.equals("patch")) {
                assertTrue(r.ir().isEmpty(), name + " resolves to nothing");
                List<Object> at = new ArrayList<>();
                for (SkaldPatches.Problem p : r.problems()) at.add(Map.of("file", p.file(), "line", (long) p.line()));
                assertEquals(plain(c.get("problems")), plain(at), name);
            } else {
                // The compiler's checks stopped it (L7); Java's floor must refuse it too.
                assertFalse(SkaldPatches.holds(r.ir().orElseThrow()).isEmpty(), name + " is refused by the floor");
            }
        }
    }
}
