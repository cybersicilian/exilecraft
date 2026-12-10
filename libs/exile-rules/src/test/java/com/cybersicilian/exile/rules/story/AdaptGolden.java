package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.codec.Tree;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * The golden adaptations the Rust port of {@link Adapt} (libs/exile-sim/rules {@code story::adapt}, #2432) is held to.
 * Over the same realm goldens and cuts as {@link StoryGolden}, each cut adapts the plan the director made at the cut
 * before to the world as it is now, and prints what became of every questline: stands, recast or closed, and why.
 */
public final class AdaptGolden {
    private AdaptGolden() {
    }

    static java.nio.file.Path file(String name) {
        return StoryGolden.DIR.resolve("adapt_" + name + ".jsonl.gz");
    }

    /** Writes the golden adaptations: {@code java ... AdaptGolden} from libs/exile-rules. */
    public static void main(String[] args) throws IOException {
        for (String c : StoryGolden.CASES) {
            try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(file(c)))) {
                out.write(render(c).getBytes(StandardCharsets.UTF_8));
            }
            System.out.println("wrote adapt_" + c);
        }
    }

    static String render(String name) throws IOException {
        List<Questline> open = new ArrayList<>();
        return StoryGolden.render(name, (turn, w, c) -> {
            List<Adapted> adapted = Adapt.all(open, w);
            open.clear();
            open.addAll(Director.plan(w, Director.Config.defaults(), Choices.seeded(c.seed())).questlines());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("turn", turn);
            m.put("adapted", Tree.encode(adapted));
            return m;
        });
    }
}
