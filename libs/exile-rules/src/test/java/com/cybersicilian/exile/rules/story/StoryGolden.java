package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The golden plans the Rust port of the director (libs/exile-sim/rules {@code story}, #1756) is held to. Each reads a
 * realm golden ({@code GoldenHistoryTest}'s), and at its snapshot turns, where the golden holds the whole state and
 * world, builds the story world from it and every event up to then, and prints one JSON line: the director's plan,
 * and a plan for one player with ties to three rulers and the memory of the first plan's first two questlines. Both
 * sides read the same realm golden, so neither runs a history.
 */
public final class StoryGolden {
    static final Path REALM = Path.of("../exile-sim/rules/tests/fixtures");
    static final Path DIR = REALM.resolve("story");
    static final List<String> CASES = List.of("featured_40", "featured_90", "plain_40", "heirs_48", "live_48",
            "live_heirs_40", "court_40");
    /** Every this many snapshots of a long golden, and its last. */
    private static final int EVERY = 4;
    static final UUID ME = UUID.fromString("00000000-0000-0000-0000-000000001756");

    private StoryGolden() {
    }

    /** Writes the golden plans: {@code java ... StoryGolden} from libs/exile-rules. */
    public static void main(String[] args) throws IOException {
        Files.createDirectories(DIR);
        for (String c : CASES) {
            try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(DIR.resolve(c + ".jsonl.gz")))) {
                out.write(render(c).getBytes(StandardCharsets.UTF_8));
            }
            System.out.println("wrote " + c);
        }
    }

    /** What one golden prints at a cut, from the story world there. A writer may keep what it saw at earlier cuts. */
    interface CutWriter {
        Map<String, Object> at(int turn, StoryWorld w, TurnConfig c);
    }

    static String render(String name) throws IOException {
        return render(name, StoryGolden::cut);
    }

    /** Runs a realm golden's history and prints {@code writer}'s line at each of its cuts. */
    @SuppressWarnings("unchecked")
    static String render(String name, CutWriter writer) throws IOException {
        StringBuilder b = new StringBuilder();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(REALM.resolve(name + ".jsonl.gz"))), StandardCharsets.UTF_8))) {
            Map<String, Object> start = (Map<String, Object>) Json.parse(in.readLine());
            TurnConfig c = RealmCodec.decodeConfig((Map<String, Object>) start.get("config"));
            WorldView world0 = RealmCodec.decodeWorld((Map<String, Object>) start.get("world"));
            List<String> snaps = new ArrayList<>();
            List<RealmEvent> all = new ArrayList<>();
            List<Map<String, Object>> cuts = new ArrayList<>();
            for (String line = in.readLine(); line != null; line = in.readLine()) snaps.add(line);
            int seen = 0;
            for (int i = 0; i < snaps.size(); i++) {
                Map<String, Object> t = (Map<String, Object>) Json.parse(snaps.get(i));
                for (Object e : (List<Object>) t.get("events")) all.add((RealmEvent) Tree.decode(e, RealmEvent.class));
                if (!t.containsKey("next")) continue;
                boolean last = i == snaps.size() - 1;
                if (seen++ % EVERY != EVERY - 1 && !last && snaps.size() > 400) continue;
                RealmState s = RealmCodec.decode((Map<String, Object>) t.get("next"));
                Map<String, Object> after = new LinkedHashMap<>((Map<String, Object>) t.get("after"));
                after.put("lands", RealmCodec.encode(world0).get("lands"));
                StoryWorld w = new StoryWorld(s, RealmCodec.decodeWorld(after), c, all);
                cuts.add(writer.at(((Number) t.get("turn")).intValue(), w, c));
            }
            for (Map<String, Object> m : cuts) b.append(Json.write(m)).append('\n');
        }
        return b.toString();
    }

    private static Map<String, Object> cut(int turn, StoryWorld w, TurnConfig c) {
        Director.Config cfg = Director.Config.defaults();
        Choices choices = Choices.seeded(c.seed());
        Director.Plan plan = Director.plan(w, cfg, choices);
        List<Bond> ties = ties(w);
        Variety.Memory memory = Variety.Memory.none();
        for (Questline q : plan.questlines().subList(0, Math.min(2, plan.questlines().size()))) {
            memory = memory.told(q, w);
        }
        Director.Plan mine = Director.planFor(w, cfg, choices, ties, memory);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("turn", turn);
        m.put("plan", Tree.encode(plan));
        m.put("ties", ties.stream().map(StoryGolden::encode).toList());
        m.put("planFor", Tree.encode(mine));
        return m;
    }

    /** A friend, a rival and a sworn lord among the living rulers of houses with realms, by id. */
    static List<Bond> ties(StoryWorld w) {
        List<Person> rulers = w.s.houses().stream().filter(h -> h.living() && !h.player()).map(House::id)
                .filter(h -> w.realm(h).isPresent()).map(w::ruler).flatMap(Optional::stream).toList();
        if (rulers.size() < 3) return List.of();
        return List.of(bond(rulers.get(1), Bond.Kind.FRIEND, w), bond(rulers.get(rulers.size() / 2), Bond.Kind.RIVAL, w),
                bond(rulers.get(rulers.size() - 1), Bond.Kind.SWORN, w));
    }

    /** A tie as JSON: the player as text, the rest as {@link Tree} writes it. */
    static Map<String, Object> encode(Bond b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("player", b.player().toString());
        m.put("other", Tree.encode(b.other()));
        m.put("kind", b.kind().name());
        m.put("questline", b.questline());
        m.put("ending", b.ending());
        m.put("turn", b.turn());
        return m;
    }

    private static Bond bond(Person p, Bond.Kind k, StoryWorld w) {
        return new Bond(ME, p.id(), k, "golden", "golden", w.turn());
    }
}
