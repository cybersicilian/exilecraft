package com.cybersicilian.exile_core.keys;

import com.cybersicilian.exile.rules.judge.JevConfig;
import com.cybersicilian.exile.rules.sim.SpacetimeLogin;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Function;

/** One running world. Only a random identifier travels with the save. Never put secrets in synced SERVER config. */
public final class WorldKeys {
    public enum Provider {
        JEV(JevConfig.KEY_ENV), OPENAI("OPENAI_API_KEY"), CLAUDE("ANTHROPIC_API_KEY");

        final String env;
        Provider(String env) { this.env = env; }
    }
    public enum Source { NONE, ENVIRONMENT, SAVED }
    public static final int LIMIT = 512;

    private final Function<String, String> environment;
    private final Path marker;
    private final Path directory;
    private final UUID id;
    private final Path file;
    private volatile Properties saved = new Properties();
    private boolean readable = true;

    public WorldKeys(Path world, Path directory, Function<String, String> environment) {
        this.environment = environment;
        this.directory = directory;
        world = world.toAbsolutePath().normalize();
        marker = world.resolve("exile-key-id");
        UUID found = UUID.randomUUID();
        try {
            if (!Files.notExists(marker, LinkOption.NOFOLLOW_LINKS)) {
                if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || Files.size(marker) > 64)
                    throw new IOException();
                found = UUID.fromString(Files.readString(marker).strip());
            }
        } catch (IOException | IllegalArgumentException e) {
            readable = false;
        }
        id = found;
        // Both path and marker must match. Copying a world or reusing a deleted folder does not inherit keys.
        file = directory.resolve(UUID.nameUUIDFromBytes((world + "\n" + id).getBytes(StandardCharsets.UTF_8)) + ".properties");
        try {
            if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(file)) throw new IOException();
            if (!Files.notExists(file)) {
                Properties p = new Properties();
                p.load(new StringReader(Files.readString(file)));
                for (Provider provider : Provider.values())
                    if (p.containsKey(provider.name()) && !valid(p.getProperty(provider.name()))) throw new IOException();
                if (p.containsKey("writer") && Provider.valueOf(p.getProperty("writer")) == Provider.JEV)
                    throw new IOException();
                saved = p;
            }
        } catch (IOException | IllegalArgumentException e) {
            readable = false;
        }
    }

    public static boolean valid(String value) {
        return !value.isEmpty() && value.length() <= LIMIT && value.chars().allMatch(c -> c >= 33 && c <= 126);
    }

    public boolean readable() { return readable; }

    public String key(Provider provider) {
        String value = saved.getProperty(provider.name());
        if (value == null) value = environment.apply(provider.env);
        return value == null ? "" : value.strip();
    }

    Source source(Provider provider) {
        if (saved.containsKey(provider.name())) return Source.SAVED;
        return key(provider).isEmpty() ? Source.NONE : Source.ENVIRONMENT;
    }

    public Provider writer() { return Provider.valueOf(saved.getProperty("writer", Provider.CLAUDE.name())); }
    public boolean selected() { return saved.containsKey("writer"); }

    /** Server thread only. A null value changes just the writer, empty removes the override. */
    void update(Provider provider, String value) throws IOException {
        if (!readable || Files.isSymbolicLink(directory) || Files.isSymbolicLink(file)) throw new IOException();
        Properties next = new Properties();
        next.putAll(saved);
        if (value != null && value.isEmpty()) {
            next.remove(provider.name());
        } else {
            if (value != null) {
                if (!valid(value)) throw new IllegalArgumentException();
                next.setProperty(provider.name(), value);
            }
            if (provider != Provider.JEV) next.setProperty("writer", provider.name());
        }
        Files.createDirectories(directory);
        if (Files.notExists(marker, LinkOption.NOFOLLOW_LINKS))
            Files.writeString(marker, id.toString(), StandardOpenOption.CREATE_NEW);
        StringWriter out = new StringWriter();
        next.store(out, null);
        Path tmp = directory.resolve(UUID.randomUUID() + ".tmp");
        try {
            SpacetimeLogin.writeOwnerOnly(tmp, out.toString());
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            saved = next;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
