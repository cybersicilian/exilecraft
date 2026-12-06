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
 * Holds the golden adaptations ({@link AdaptGolden}) to the Java {@link Adapt}, so a change here that the Rust port
 * (libs/exile-sim/rules {@code story::adapt}, #2432) does not have is seen at once. After a change that is meant,
 * write them again (from libs/exile-rules, with the sources compiled to {@code out}: {@code java -cp out
 * com.cybersicilian.exile.rules.story.AdaptGolden}), then make the same change in the Rust until
 * {@code cargo test --test adapt} passes.
 */
class AdaptGoldenTest {
    static List<String> cases() {
        return StoryGolden.CASES;
    }

    @ParameterizedTest
    @MethodSource("cases")
    void goldenAdaptationsAreThisJavas(String name) throws IOException {
        Path file = AdaptGolden.file(name);
        assertTrue(Files.exists(file), "no " + file + "; see this class's javadoc");
        String then;
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            then = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        List<String> was = then.lines().toList();
        List<String> now = AdaptGolden.render(name).lines().toList();
        for (int i = 0; i < Math.min(was.size(), now.size()); i++) {
            assertEquals(was.get(i), now.get(i), name + " differs from its golden adaptations at cut " + (i + 1)
                    + ". If Adapt was meant to change, write them again and change the Rust with them");
        }
        assertEquals(was.size(), now.size(), name + " has another number of cuts than its golden adaptations");
    }
}
