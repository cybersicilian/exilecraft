package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.codec.Tree;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * The golden ties and renown the Rust port of {@link Bonds}, {@link Renown} and {@link Epithet} (libs/exile-sim/rules
 * {@code story::ties}, #2433) is held to. Over the same realm goldens and cuts as {@link StoryGolden}, one player
 * starts with {@link StoryGolden#ties}, and at each cut walks the director's plan: for every questline, the ties each
 * of its endings would leave (compact, with the deeds the ending adds), then the one ending chosen (by turn and place
 * in the plan), whose ties carry on in full and whose deeds go to the player's renown.
 */
public final class TiesGolden {
    private TiesGolden() {
    }

    static Path file(String name) {
        return StoryGolden.DIR.resolve("ties_" + name + ".jsonl.gz");
    }

    /** Writes the golden ties: {@code java ... TiesGolden} from libs/exile-rules. */
    public static void main(String[] args) throws IOException {
        for (String c : StoryGolden.CASES) {
            try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(file(c)))) {
                out.write(render(c).getBytes(StandardCharsets.UTF_8));
            }
            System.out.println("wrote ties_" + c);
        }
    }

    static String render(String name) throws IOException {
        List<Bond> ties = new ArrayList<>();
        Renown[] renown = {Renown.none(StoryGolden.ME)};
        return StoryGolden.render(name, (turn, w, c) -> {
            if (ties.isEmpty()) ties.addAll(StoryGolden.ties(w));
            List<Questline> plan = Director.plan(w, Director.Config.defaults(), Choices.seeded(c.seed())).questlines();
            List<Map<String, Object>> steps = new ArrayList<>();
            for (int i = 0; i < plan.size(); i++) {
                Questline q = plan.get(i);
                if (q.endings().isEmpty()) continue;
                List<Map<String, Object>> each = new ArrayList<>();
                for (Ending e : q.endings()) {
                    Bonds.Result r = Bonds.after(StoryGolden.ME, ties, q.id(), e, w);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("ending", e.key());
                    m.put("ties", r.ties().stream().map(TiesGolden::compact).toList());
                    m.put("added", Tree.encode(r.deeds().subList(e.deeds().size(), r.deeds().size())));
                    each.add(m);
                }
                Ending chosen = q.endings().get(Math.floorMod(turn + i, q.endings().size()));
                Bonds.Result r = Bonds.after(StoryGolden.ME, ties, q.id(), chosen, w);
                ties.clear();
                ties.addAll(r.ties());
                renown[0] = renown[0].after(r.deeds(), Epithet.defaults());
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("questline", q.id());
                m.put("endings", each);
                m.put("chosen", chosen.key());
                steps.add(m);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("turn", turn);
            m.put("steps", steps);
            m.put("ties", ties.stream().map(StoryGolden::encode).toList());
            m.put("renown", encode(renown[0]));
            return m;
        });
    }

    /** A tie in short: the figure's id and the kind. */
    static String compact(Bond b) {
        return b.other().v() + ":" + b.kind().name();
    }

    /** Renown as JSON: the tally by deed, in the deeds' order, and the epithet's key if one is earned. */
    static Map<String, Object> encode(Renown r) {
        Map<String, Object> tally = new LinkedHashMap<>();
        r.tally().forEach((k, n) -> tally.put(k.name(), n));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tally", tally);
        r.epithet().ifPresent(e -> m.put("epithet", e.key()));
        return m;
    }
}
