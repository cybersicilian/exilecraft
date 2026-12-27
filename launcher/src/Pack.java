package exile;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;
import static exile.Release.*;

/** Materializes only the client portion of a Modrinth pack into a fresh directory. */
final class Pack {
    static final Set<String> ROOTS = Set.of("mods", "config", "defaultconfigs", "resourcepacks",
            "shaderpacks", "moonlight-global-datapacks", "dynamic-resource-pack-cache");
    private final Path game, cache;
    private final Set<Path> consumed = new HashSet<>();
    private final List<Path> reuse;
    private final Consumer<String> status;
    private long remaining = 8192 * MIB;

    Pack(Path game, Path cache, List<Path> reuse, Consumer<String> status) {
        this.game = game;
        this.cache = cache;
        this.reuse = reuse;
        this.status = status;
    }

    private Path output(String name, long size) throws IOException {
        String[] parts = name.split("/", -1);
        if (name.equals("observable_announce") && size == 0) return game.resolve(name);
        if (parts.length < 2 || !ROOTS.contains(parts[0]) || name.contains("\\") || name.contains(":"))
            throw new IOException("Unsupported pack path " + name);
        for (String part : parts) {
            if (part.isBlank() || part.equals(".") || part.endsWith(".") || part.endsWith(" "))
                throw new IOException("Unsafe pack path " + name);
        }
        if (size < 0 || size > 1024 * MIB || (remaining -= size) < 0)
            throw new IOException("Invalid size for " + name);
        Path file = game.resolve(name);
        Files.createDirectories(file.getParent());
        return file;
    }

    void install(Path file) throws IOException {
        try (var zip = new ZipFile(file.toFile())) {
            var index = zip.getEntry("modrinth.index.json");
            if (index == null) throw new IOException("Missing Modrinth index");
            var pack = parse(zip.getInputStream(index), 16 << 20);
            var deps = pack.getAsJsonObject("dependencies");
            if (!pack.get("name").getAsString().equals("Exilecraft") ||
                !pack.get("game").getAsString().equals("minecraft") ||
                pack.get("formatVersion").getAsInt() != 1 ||
                !deps.get("minecraft").getAsString().equals(Target.MC) ||
                !deps.get("neoforge").getAsString().equals(Target.NEO))
                throw new IOException("Expected Exilecraft for Minecraft " + Target.MC + " and NeoForge " + Target.NEO);
            var files = pack.getAsJsonArray("files");
            int count = 0;
            for (var item : files) {
                var mod = item.getAsJsonObject();
                count++;
                var env = mod.getAsJsonObject("env");
                if (env != null && env.has("client") && !"required".equals(env.get("client").getAsString())) continue;
                String path = mod.get("path").getAsString();
                status.accept("Checking " + count + " / " + files.size() + "    " + Path.of(path).getFileName());
                dependency(mod, output(path, mod.get("fileSize").getAsLong()));
            }
            for (String layer : List.of("overrides/", "client-overrides/")) {
                status.accept("Installing " + layer + " …");
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    if (entry.isDirectory() || !entry.getName().startsWith(layer)) continue;
                    Path out = output(entry.getName().substring(layer.length()), entry.getSize());
                    if (layer.equals("client-overrides/")) Files.deleteIfExists(out);
                    write(zip.getInputStream(entry), out, entry.getSize());
                    if (Files.size(out) != entry.getSize()) throw new IOException("Truncated " + entry.getName());
                }
            }
            if (!Files.isRegularFile(game.resolve("mods/exile_core.jar")))
                throw new IOException("Exile Core is missing. Use the full Exilecraft export.");
        }
    }

    void clearDownloads() {
        for (Path file : consumed) {
            try { Files.deleteIfExists(file); }
            catch (IOException ignored) { /* a verified copy can safely be reused */ }
        }
    }

    private void dependency(JsonObject item, Path out) throws IOException {
        long size = item.get("fileSize").getAsLong();
        String hash = item.getAsJsonObject("hashes").get("sha512").getAsString();
        if (!hash.matches("[0-9a-f]{128}")) throw new IOException("Missing SHA-512 for " + out);

        Path cached = cache.resolve(hash);
        if (Files.isSymbolicLink(cache)) throw new IOException("Linked cache directory");
        if (Files.isRegularFile(cached, LinkOption.NOFOLLOW_LINKS) && Files.size(cached) == size &&
                sha(cached, "SHA-512").equals(hash)) {
            Files.copy(cached, out);
            if (!sha(out, "SHA-512").equals(hash)) throw new IOException("Download cache changed");
            consumed.add(cached);
            return;
        }
        for (Path source : reuse) {
            Path copy = source.resolve(game.relativize(out));
            if (Files.isRegularFile(copy) && Files.size(copy) == size && sha(copy, "SHA-512").equals(hash)) {
                Files.copy(copy, out);
                if (!sha(out, "SHA-512").equals(hash)) throw new IOException("Source changed: " + copy);
                return;
            }
        }
        if (Files.exists(out)) throw new IOException("Duplicate " + out);
        IOException last = null;
        for (var value : item.getAsJsonArray("downloads")) {
            URI url = URI.create(value.getAsString());
            if (!"cdn.modrinth.com".equalsIgnoreCase(url.getHost())) continue;
            try {
                write(web(url), out, size);
                if (Files.size(out) == size && sha(out, "SHA-512").equals(hash)) {
                    Files.createDirectories(cache);
                    Files.copy(out, cached, StandardCopyOption.REPLACE_EXISTING);
                    consumed.add(cached);
                    return;
                }
                throw new IOException("SHA-512 or size mismatch");
            } catch (IOException e) {
                Files.deleteIfExists(out);
                last = e;
            }
        }
        throw new IOException("Could not verify " + out.getFileName() + ": " +
                (last == null ? "no Modrinth source" : last.getMessage()));
    }
}
