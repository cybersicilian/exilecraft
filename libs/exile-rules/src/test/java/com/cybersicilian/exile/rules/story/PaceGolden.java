package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.judge.Json;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.GZIPOutputStream;

/**
 * The golden traces the Rust port of the pace (libs/exile-sim/rules {@code story::pace}, #1756) is held to. For each
 * seed it runs a year of seen days at one place, as {@link PacingTest#aYearKeepsItsRests} does, with days missed and
 * counted twice, troubles that go on under one id, hurts and relief, and prints one JSON line per call: the call, the
 * tension after it and what the pace answers of it then. The Rust replays the calls, so it needs no {@link Random}.
 */
public final class PaceGolden {
    static final Path FILE = StoryGolden.DIR.resolve("pace.jsonl.gz");
    private static final int SEEDS = 24;
    private static final int YEAR = 168;
    private static final Pacing PACE = Pacing.defaults();

    private PaceGolden() {
    }

    /** Writes the golden traces: {@code java ... PaceGolden} from libs/exile-rules. */
    public static void main(String[] args) throws IOException {
        Files.createDirectories(StoryGolden.DIR);
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(FILE))) {
            out.write(render().getBytes(StandardCharsets.UTF_8));
        }
        System.out.println("wrote " + FILE);
    }

    static String render() {
        StringBuilder b = new StringBuilder();
        for (long seed = 1; seed <= SEEDS; seed++) {
            for (Map<String, Object> line : year(seed)) b.append(Json.write(line)).append('\n');
        }
        return b.toString();
    }

    private static List<Map<String, Object>> year(long seed) {
        Random rng = new Random(seed);
        List<Map<String, Object>> out = new ArrayList<>();
        Tension t = PACE.fresh();
        out.add(line(seed, "fresh", t));
        String lastId = null;
        Blow lastBlow = null;
        for (long day = 1; day <= YEAR; day++) {
            if (rng.nextDouble() < 0.15) continue; // nobody near: the day does not count
            t = PACE.seen(t, day);
            out.add(op(line(seed, "seen", t), "day", day));
            if (rng.nextDouble() < 0.1) {
                t = PACE.seen(t, day);
                out.add(op(line(seed, "seen", t), "day", day));
            }
            for (Blow blow : Blow.values()) {
                double odds = blow.people() ? PACE.odds(t, 0.25, 1) : 0.04;
                if (rng.nextDouble() >= odds || !PACE.may(t, blow)) continue;
                boolean goesOn = lastBlow == blow && rng.nextDouble() < 0.5;
                String id = goesOn ? lastId : blow.name().toLowerCase() + day;
                t = PACE.blow(t, blow, id);
                out.add(op(op(line(seed, "blow", t), "blow", blow.name()), "id", id));
                lastBlow = blow;
                lastId = id;
                if (blow.people() && rng.nextDouble() < 0.4) {
                    double amount = rng.nextInt(5) == 0 ? 1.5 : rng.nextDouble();
                    t = PACE.hurt(t, amount);
                    out.add(op(line(seed, "hurt", t), "amount", amount));
                }
            }
            if (t.hurt() > 0 && rng.nextDouble() < 0.08) {
                t = PACE.relieved(t);
                out.add(line(seed, "relieved", t));
            }
        }
        return out;
    }

    private static Map<String, Object> op(Map<String, Object> m, String key, Object value) {
        m.put(key, value);
        return m;
    }

    private static Map<String, Object> line(long seed, String op, Tension t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seed", seed);
        m.put("op", op);
        m.put("t", encode(t));
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("rested", PACE.rested(t));
        q.put("may", Arrays.stream(Blow.values()).map(b -> PACE.may(t, b)).toList());
        q.put("mayTone", Arrays.stream(Tone.values()).map(x -> PACE.may(t, x)).toList());
        q.put("kindnessFirst", PACE.kindnessFirst(t));
        q.put("odds", List.of(PACE.odds(t, 0.3, 1), PACE.odds(t, 0.2, 0.25), PACE.odds(t, 2 / 3.0, 1)));
        q.put("ease", List.of(PACE.ease(t, 100), PACE.ease(t, 37.5)));
        m.put("q", q);
        return m;
    }

    /** A tension as JSON, its fields by their names. */
    static Map<String, Object> encode(Tension t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seen", t.seen());
        m.put("lastDay", t.lastDay());
        m.put("restUntil", t.restUntil());
        m.put("first", t.first());
        m.put("last", t.last());
        m.put("lastRest", t.lastRest());
        m.put("hurt", t.hurt());
        m.put("relieved", t.relieved());
        return m;
    }
}
