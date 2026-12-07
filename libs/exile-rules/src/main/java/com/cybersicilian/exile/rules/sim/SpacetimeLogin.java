package com.cybersicilian.exile.rules.sim;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The SpacetimeDB account this machine is logged in as, for what only an account may do (making a database on
 * Maincloud). {@code EXILE_SIM_OWNER_TOKEN} in the environment wins; else the {@code spacetime} CLI's login, the
 * {@code spacetimedb_token} line of {@code ~/.config/spacetime/cli.toml}. The token is never logged or shown.
 */
public final class SpacetimeLogin {
    public static final String ENV = "EXILE_SIM_OWNER_TOKEN";

    private SpacetimeLogin() {
    }

    public static Optional<String> token() {
        String env = System.getenv(ENV);
        if (env != null && !env.isBlank()) return Optional.of(env.strip());
        return fromCli(Path.of(System.getProperty("user.home"), ".config", "spacetime", "cli.toml"));
    }

    static Optional<String> fromCli(Path cliToml) {
        try {
            if (!Files.isReadable(cliToml)) return Optional.empty();
            return Files.readAllLines(cliToml).stream().map(String::strip)
                    .filter(l -> l.startsWith("spacetimedb_token")).map(l -> l.substring(l.indexOf('=') + 1).strip())
                    .map(v -> v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2 ? v.substring(1, v.length() - 1) : v)
                    .filter(v -> !v.isBlank()).findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
