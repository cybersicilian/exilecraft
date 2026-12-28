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
    final List<Path> reuse;
    final Consumer<String> status;
    private long remaining = 8192 * MIB;
    // Local reuse runs sequentially before the download workers start.
    private final byte[] copyBuffer = new byte[65536];

    Pack(Path game, Path cache, List<Path> reuse, Consumer<String> status) {
        this.game = game;
        this.cache = cache;
        this.reuse = reuse;
        this.status = status;
    }

    Path output(String name, long size) throws IOException {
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

    static JsonObject index(ZipFile zip) throws IOException {
        var index = zip.getEntry("modrinth.index.json");
        if (index == null) throw new IOException("Missing Modrinth index");
        return parse(zip.getInputStream(index), 16 << 20);
    }

    void install(Path file) throws IOException {
        try (var zip = new ZipFile(file.toFile())) {
            var pack = index(zip);
            var deps = pack.getAsJsonObject("dependencies");
            if (!pack.get("name").getAsString().equals("Exilecraft") ||
                !pack.get("game").getAsString().equals("minecraft") ||
                pack.get("formatVersion").getAsInt() != 1 ||
                !deps.get("minecraft").getAsString().equals(Target.MC) ||
                !deps.get("neoforge").getAsString().equals(Target.NEO))
                throw new IOException("Expected Exilecraft for Minecraft " + Target.MC + " and NeoForge " + Target.NEO);
            dependencies(pack);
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

    void dependencies(JsonObject pack) throws IOException {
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
    }

    void cache(Path out, String hash) throws IOException {
        if (Files.isSymbolicLink(cache)) throw new IOException("Linked cache directory");
        Files.createDirectories(cache);
        Path copy = cache.resolve(hash);
        Files.copy(out,copy,StandardCopyOption.REPLACE_EXISTING);
        consumed.add(copy);
    }

    boolean reuse(Path out, String hash, long size, String algorithm, Path prior) throws IOException {
        if (Files.exists(out, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Duplicate " + out);
        Path cached = cache.resolve(hash);
        if (Files.isSymbolicLink(cache)) throw new IOException("Linked cache directory");
        var candidates = new LinkedHashSet<Path>();
        candidates.add(cached);
        if (prior!=null) candidates.add(prior);
        for (Path source : reuse) candidates.add(source.resolve(game.relativize(out)));
        for (Path copy : candidates) {
            if (!Files.isRegularFile(copy, LinkOption.NOFOLLOW_LINKS) || Files.size(copy) != size) continue;
            // The destination is still private staging. Verify exactly what landed there, avoiding a
            // second full read of every old instance. No file is shared between published versions.
            try (var source = Files.newInputStream(copy, LinkOption.NOFOLLOW_LINKS);
                 var dest = Files.newOutputStream(out, StandardOpenOption.CREATE_NEW)) {
                long left = size;
                for (int n; (n = source.read(copyBuffer)) != -1;) {
                    if ((left -= n) < 0) throw new IOException("File grew during copy");
                    dest.write(copyBuffer, 0, n);
                }
            }
            if (Files.size(out) == size && sha(out, algorithm).equals(hash)) {
                if (copy.equals(cached)) consumed.add(copy);
                return true;
            }
            Files.delete(out); // A stale cache file can have the right length. Try the next source.
        }
        return false;
    }

    private void dependency(JsonObject item, Path out) throws IOException {
        long size = item.get("fileSize").getAsLong();
        String hash = item.getAsJsonObject("hashes").get("sha512").getAsString();
        if (!hash.matches("[0-9a-f]{128}")) throw new IOException("Missing SHA-512 for " + out);

        if (reuse(out,hash,size,"SHA-512",null)) return;
        IOException last = null;
        for (var value : item.getAsJsonArray("downloads")) {
            URI url = URI.create(value.getAsString());
            if (!"cdn.modrinth.com".equalsIgnoreCase(url.getHost())) continue;
            try {
                write(web(url), out, size);
                if (Files.size(out) == size && sha(out, "SHA-512").equals(hash)) {
                    cache(out,hash);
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
