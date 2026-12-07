package com.cybersicilian.exile.rules.story;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Holds the golden traces ({@link PaceGolden}) to the Java pace, so a change here that the Rust port
 * (libs/exile-sim/rules {@code story::pace}, #1756) does not have is seen at once. After a change that is meant, write
 * them again ({@code java -cp out com.cybersicilian.exile.rules.story.PaceGolden} from libs/exile-rules), then make the
 * same change in the Rust until {@code cargo test --test pace} passes.
 */
class PaceGoldenTest {
    @Test
    void goldenTracesAreThisJavas() throws IOException {
        assertTrue(Files.exists(PaceGolden.FILE), "no " + PaceGolden.FILE + "; see this class's javadoc");
        String then;
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(PaceGolden.FILE))) {
            then = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        List<String> was = then.lines().toList();
        List<String> now = PaceGolden.render().lines().toList();
        for (int i = 0; i < Math.min(was.size(), now.size()); i++) {
            assertEquals(was.get(i), now.get(i), "the pace differs from its golden trace at line " + (i + 1)
                    + ". If it was meant to change, write the traces again and change the Rust with them");
        }
        assertEquals(was.size(), now.size(), "the pace's trace is another length than its golden");
    }
}
