package com.cybersicilian.exile.rules.realm;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Holds the golden histories ({@link Golden}) to the Java rules, so a change here that the Rust port does not have is
 * seen at once. After a change that is meant, write them again with
 * {@code EXILE_GOLDEN=write ./gradlew :exile-rules:test --tests '*GoldenHistoryTest'}, then make the same change in
 * libs/exile-sim/rules until {@code cargo test} there passes.
 */
class GoldenHistoryTest {
    private static final Path DIR = Path.of("../exile-sim/rules/tests/fixtures");
    private static final boolean WRITE = "write".equals(System.getenv("EXILE_GOLDEN"));

    @ParameterizedTest
    @EnumSource(Golden.Case.class)
    void goldenHistoriesAreThisJavas(Golden.Case c) throws IOException {
        String now = c.render();
        if (WRITE) write(c, now);
        Path file = DIR.resolve(c.file());
        assertTrue(Files.exists(file), "no " + file + "; see this class's javadoc");
        List<String> then = read(file).lines().toList();
        List<String> lines = now.lines().toList();
        for (int i = 0; i < Math.min(then.size(), lines.size()); i++) {
            assertEquals(then.get(i).hashCode(), lines.get(i).hashCode(), c + " differs from its golden history at line "
                    + (i + 1) + " (a turn a line after the first). If the rules were meant to change, write the golden "
                    + "histories again and change libs/exile-sim/rules with them; see GoldenHistoryTest's javadoc");
        }
        assertEquals(then.size(), lines.size(), c + " has another length than its golden history");
    }

    static void write(Golden.Case c, String text) throws IOException {
        Files.createDirectories(DIR);
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(DIR.resolve(c.file())))) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String read(Path file) throws IOException {
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
