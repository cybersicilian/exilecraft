package com.cybersicilian.exile.rules.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpacetimeLoginTest {
    @TempDir
    Path dir;

    @Test
    void readsTheCliLogin() throws IOException {
        Path cli = dir.resolve("cli.toml");
        Files.writeString(cli, "default_server = \"maincloud\"\nspacetimedb_token = \"abc.def.ghi\"\n\n[[server_configs]]\n");
        assertEquals(Optional.of("abc.def.ghi"), SpacetimeLogin.fromCli(cli));
    }

    @Test
    void noFileOrNoLoginIsNone() throws IOException {
        assertTrue(SpacetimeLogin.fromCli(dir.resolve("missing.toml")).isEmpty());
        Path cli = dir.resolve("cli.toml");
        Files.writeString(cli, "default_server = \"maincloud\"\n");
        assertTrue(SpacetimeLogin.fromCli(cli).isEmpty());
    }
}
