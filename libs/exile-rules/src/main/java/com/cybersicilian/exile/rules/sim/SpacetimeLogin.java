package com.cybersicilian.exile.rules.sim;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;

/**
 * The SpacetimeDB account this machine is logged in as, for what only an account may do (making a database on
 * Maincloud). {@code EXILE_SIM_OWNER_TOKEN} in the environment wins; else the token the game signed in for itself
 * ({@link SpacetimeWebLogin}, kept owner-only in the file the caller names); else the {@code spacetime} CLI's login,
 * the {@code spacetimedb_token} line of {@code ~/.config/spacetime/cli.toml}. The token is never logged or shown.
 */
public final class SpacetimeLogin {
    public static final String ENV = "EXILE_SIM_OWNER_TOKEN";

    private SpacetimeLogin() {
    }

    /** The account token from the environment or the CLI's login. */
    public static Optional<String> token() {
        return token(null);
    }

    /** @param stored the file an in-game sign-in keeps its token in, or null for none */
    public static Optional<String> token(Path stored) {
        String env = System.getenv(ENV);
        if (env != null && !env.isBlank()) return Optional.of(env.strip());
        Optional<String> own = stored == null ? Optional.empty() : fromFile(stored);
        return own.isPresent() ? own
                : fromCli(Path.of(System.getProperty("user.home"), ".config", "spacetime", "cli.toml"));
    }

    /** Keeps a signed-in account token in {@code file}, readable by the owner only where the file system allows. */
    public static void store(Path file, String token) throws IOException {
        writeOwnerOnly(file, token.strip() + "\n");
    }

    /** Forgets the stored token when it is {@code token} (the account refused it); whether it did. */
    public static boolean forget(Path file, String token) {
        try {
            return fromFile(file).filter(token.strip()::equals).isPresent() && Files.deleteIfExists(file);
        } catch (IOException e) {
            return false;
        }
    }

    /** Writes {@code text} to a new {@code file} (any old one replaced) that only its owner may read. */
    public static void writeOwnerOnly(Path file, String text) throws IOException {
        Files.deleteIfExists(file);
        try {
            Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } catch (UnsupportedOperationException e) {
            Files.createFile(file);
        }
        Files.writeString(file, text);
    }

    static Optional<String> fromFile(Path file) {
        try {
            if (!Files.isReadable(file)) return Optional.empty();
            return Files.readString(file).lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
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
