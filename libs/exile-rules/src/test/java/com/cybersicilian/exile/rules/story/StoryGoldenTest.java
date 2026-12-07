package com.cybersicilian.exile.rules.story;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Holds the golden plans ({@link StoryGolden}) to the Java director, so a change here that the Rust port
 * (libs/exile-sim/rules {@code story}, #1756) does not have is seen at once. After a change that is meant, write them
 * again (from libs/exile-rules, with the sources compiled to {@code out}: {@code java -cp out
 * com.cybersicilian.exile.rules.story.StoryGolden}), then make the same change in the Rust until
 * {@code cargo test --test story} passes.
 */
class StoryGoldenTest {
    static List<String> cases() {
        return StoryGolden.CASES;
    }

    @ParameterizedTest
    @MethodSource("cases")
    void goldenPlansAreThisJavas(String name) throws IOException {
        Path file = StoryGolden.DIR.resolve(name + ".jsonl.gz");
        assertTrue(Files.exists(file), "no " + file + "; see this class's javadoc");
        String then;
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            then = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        List<String> was = then.lines().toList();
        List<String> now = StoryGolden.render(name).lines().toList();
        for (int i = 0; i < Math.min(was.size(), now.size()); i++) {
            assertEquals(was.get(i), now.get(i), name + " differs from its golden plans at cut " + (i + 1)
                    + ". If the director was meant to change, write them again and change the Rust with them");
        }
        assertEquals(was.size(), now.size(), name + " has another number of cuts than its golden plans");
    }
}
