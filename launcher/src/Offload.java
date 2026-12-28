package exile;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

import static exile.Instances.*;
import static exile.Release.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;

/** Cold instances keep all player data and every unique file. Only byte-identical mod JARs
 * shared with the new pack can be omitted. When a JAR leaves the pack its last copy stays
 * in the archive, so older builds can still be restored offline. */
final class Offload {
    static final String FOLDER = ".exilecraft-offloaded";
    private static final String INDEX = ".shared-jars.json";
    private static final int LIMIT = 2 << 20;

    static List<Installed> archived(Target t) throws IOException {
        Path root = t.instances().resolve(FOLDER);
        return Files.isDirectory(root, NOFOLLOW_LINKS) ? Instances.scan(root) : List.of();
    }

    private static Path mods(Installed item) throws IOException {
        Path path = item.game().resolve("mods");
        if (!Files.isDirectory(item.game(), NOFOLLOW_LINKS) || !Files.isDirectory(path, NOFOLLOW_LINKS))
            throw new IOException("Missing or linked mods directory in " + item.id());
        return path;
    }

    private static boolean jar(String name) {
        return name.endsWith(".jar") && !name.contains("/") && !name.contains("\\") && !name.contains(":");
    }

    private static boolean managed(Installed item) throws IOException {
        Path manifest = item.dir().resolve(Delivery.INDEX);
        if (Files.exists(manifest, NOFOLLOW_LINKS))
            return Files.isRegularFile(manifest, NOFOLLOW_LINKS) && item.hash().equals(sha(manifest,"SHA-256"));
        // Pre-policy standalone imports and private trials have no verified delivery inventory.
        var receipt = parse(Files.newInputStream(item.dir().resolve(RECEIPT)),65536);
        return receipt.has("localPack") && receipt.get("localPack").getAsBoolean();
    }

    // Called under the install lock only after registration and the active pointer succeeded.
    static void afterInstall(Target t, Installed fresh, List<Installed> previous, Installed active,
                             Path migrated, Consumer<String> progress) {
        if (previous.size() < 2) return;
        try {
            t.requireClosed();
            Path root = t.instances();
            if (!Files.isDirectory(root, NOFOLLOW_LINKS)) return;
            Installed good = pointed(t, GOOD, previous);
            if (good == null && Files.exists(root.resolve(GOOD), NOFOLLOW_LINKS)) return;
            // A private test instance may be active. Keep a managed rollback as well.
            Installed fallback = active != null && managed(active) ? active : null;
            var hashes = new HashMap<String,String>();
            for (Installed old : previous) {
                try {
                    if (!managed(old)) continue;
                    if (fallback == null) fallback = old;
                    if (old.equals(fallback) || old.equals(good) || old.equals(active) || old.game().equals(migrated)
                            || Files.exists(old.dir().resolve(".keep"), NOFOLLOW_LINKS)) continue;
                    progress.accept("Offloading " + old.title() + " …");
                    archive(t, old, fresh, hashes);
                } catch (IOException | RuntimeException failure) {
                    progress.accept("Skipped cleanup for " + old.title() + ": " + failure.getMessage());
                }
            }
        } catch (IOException | RuntimeException failure) {
            progress.accept("Cleanup deferred: " + failure.getMessage());
        }
    }

    private static void archive(Target t, Installed old, Installed fresh, Map<String,String> hashes)
            throws IOException {
        Path root = t.instances().resolve(FOLDER);
        if (Files.notExists(root, NOFOLLOW_LINKS)) Files.createDirectory(root);
        Path dest = root.resolve(old.id());
        if (!Files.isDirectory(root, NOFOLLOW_LINKS) || Files.exists(dest, NOFOLLOW_LINKS)
                || Files.exists(old.dir().resolve(INDEX), NOFOLLOW_LINKS)) return;
        Path from = mods(old), keep = mods(fresh);
        // A later Compact launch can park this JAR, so it cannot back another build's restore.
        var optional=ClientFeatures.catalog().names();
        var shared = new JsonObject();
        try (var files = Files.newDirectoryStream(from)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                Path copy = keep.resolve(name);
                if (optional.contains(name) || !jar(name) || !Files.isRegularFile(file, NOFOLLOW_LINKS)
                        || !Files.isRegularFile(copy, NOFOLLOW_LINKS) || Files.size(file) != Files.size(copy)) continue;
                String digest = hashes.get(name);
                if (digest == null) {
                    digest = sha(copy, "SHA-256");
                    hashes.put(name, digest);
                }
                if (digest.equals(sha(file, "SHA-256"))) shared.addProperty(name, digest);
            }
        }
        byte[] bytes = JSON.toJson(shared).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (bytes.length > LIMIT) return;
        t.requireClosed();
        if (!t.unregister(old)) return;
        // Move before thinning. Even an interrupted operation never exposes a partial playable instance.
        try {
            Files.move(old.dir(), dest, ATOMIC_MOVE);
        } catch (IOException error) {
            t.register(old.game(), old.id(), old.title());
            throw error;
        }
        Path temp = Files.createTempFile(dest, ".index-", ".tmp");
        try {
            Files.write(temp, bytes);
            Files.move(temp, dest.resolve(INDEX), ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temp); }
        if (!shared.equals(parse(Files.newInputStream(dest.resolve(INDEX)), LIMIT)))
            throw new IOException("Could not verify shared JAR index");
        Path archivedMods = mods(new Installed(dest, old.title(), old.hash()));
        for (var entry : shared.entrySet()) {
            Path file = archivedMods.resolve(entry.getKey());
            if (Files.isRegularFile(file, NOFOLLOW_LINKS) && entry.getValue().getAsString().equals(sha(file, "SHA-256")))
                Files.delete(file);
        }
    }

    static Installed restore(Target t, Installed item, Consumer<String> progress) throws IOException {
        t.requireClosed();
        return locked(t, () -> restoreLocked(t, item, progress));
    }

    static Installed restoreLocked(Target t, Installed item, Consumer<String> progress) throws IOException {
        var cold = archived(t);
        if (!cold.contains(item)) throw new IOException("Offloaded build changed. Refresh and retry.");
        Path dest = t.instances().resolve(item.id());
        if (Files.exists(dest, NOFOLLOW_LINKS)) throw new IOException("Instance folder already exists: " + dest);
        var sources = list(t);
        sources.addAll(cold);
        progress.accept("Restoring " + item.title() + " …");
        Path index = item.dir().resolve(INDEX);
        Path dir = mods(item);
        if (Files.exists(index, NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(index, NOFOLLOW_LINKS)) throw new IOException("Invalid archive index");
            var shared = parse(Files.newInputStream(index), LIMIT);
            var optional=ClientFeatures.catalog().names();
            for (var entry : shared.entrySet()) {
                String name = entry.getKey(), digest = entry.getValue().getAsString();
                if (!jar(name) || !digest.matches("[0-9a-f]{64}")) throw new IOException("Invalid shared JAR");
                recover(dir.resolve(name), digest, sources, optional);
            }
        }
        if (!Files.isRegularFile(dir.resolve("exile_core.jar"), NOFOLLOW_LINKS))
            throw new IOException("Missing Exile Core");
        t.requireClosed();
        var restored = new Installed(dest, item.title(), item.hash());
        Files.move(item.dir(), dest, ATOMIC_MOVE);
        try {
            t.register(restored.game(), restored.id(), restored.title());
        } catch (IOException | RuntimeException failure) {
            Files.move(dest, item.dir(), ATOMIC_MOVE);
            throw failure;
        }
        Files.deleteIfExists(dest.resolve(INDEX));
        ServerList.invite(t, restored.game());
        point(t.instances(), ACTIVE, restored);
        return restored;
    }

    private static void recover(Path output, String digest, List<Installed> sources, Set<String> optional) throws IOException {
        if (Files.exists(output, NOFOLLOW_LINKS)) {
            if (Files.isRegularFile(output, NOFOLLOW_LINKS) && digest.equals(sha(output, "SHA-256"))) return;
            throw new IOException("Modified file in archive: " + output);
        }
        for (var source : sources) {
            if (!Files.isDirectory(source.game(),NOFOLLOW_LINKS)) continue;
            Path dir = source.game().resolve("mods");
            Path file = dir.resolve(output.getFileName());
            // Older archive indexes can still point at a file parked by a later launcher.
            if (Files.notExists(file,NOFOLLOW_LINKS) && optional.contains(output.getFileName().toString()))
                file=ClientFeatures.parked(source.game(),output.getFileName().toString());
            if (!Files.isDirectory(dir, NOFOLLOW_LINKS) || !Files.isRegularFile(file, NOFOLLOW_LINKS)
                    || !digest.equals(sha(file, "SHA-256"))) continue;
            Path temp = Files.createTempFile(output.getParent(), ".restore-", ".tmp");
            try {
                Files.copy(file, temp, StandardCopyOption.REPLACE_EXISTING);
                if (!digest.equals(sha(temp, "SHA-256"))) throw new IOException("Source changed during restore");
                Files.move(temp, output, ATOMIC_MOVE);
                return;
            } finally { Files.deleteIfExists(temp); }
        }
        throw new IOException("Missing verified copy of " + output.getFileName() + ". Your saves are still archived.");
    }
}
