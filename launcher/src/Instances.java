package exile;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.function.Consumer;
import static exile.Release.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Never update in place. An instance is visible only after its complete tree is ready. */
final class Instances {
    static final String RECEIPT = ".exilecraft-release.json";
    static final List<String> PLAYER = List.of("saves", "screenshots", "options.txt", "optionsof.txt",
            "servers.dat", "servers.dat_old", ServerList.MARKER, "journeymap", "XaeroWorldMap", "XaeroWaypoints", "xaero",
            "exile_core/sleeper_slots.dat", "exile_core/sleeper_retiring.dat",
            "resourcepacks", "shaderpacks");
    record Installed(Path dir, String title, String hash) {
        Path game() { return dir.resolve(".minecraft"); }
        String id() { return dir.getFileName().toString(); }
        boolean archived() { return dir.getParent() != null && dir.getParent().endsWith(Offload.FOLDER); }
        public String toString() { return archived() ? "↓  " + title + " (offloaded)" : title; }
    }

    static List<Installed> list(Target target) throws IOException {
        return scan(target.instances());
    }

    static List<Installed> scan(Path root) throws IOException {
        var result = new ArrayList<Installed>();
        if (!Files.isDirectory(root)) return result;
        try (var paths = Files.list(root)) {
            for (Path dir : paths.filter(p -> p.getFileName().toString().matches("Exilecraft-[0-9a-f]{12}")).toList()) {
                Path marker = dir.resolve(RECEIPT);
                if (!Files.isDirectory(dir, NOFOLLOW_LINKS) || !Files.isRegularFile(marker, NOFOLLOW_LINKS)) continue;
                var data = parse(Files.newInputStream(marker), 65536);
                String hash = data.get("sha256").getAsString();
                if (!hash.matches("[0-9a-f]{64}")) continue;
                String title = data.get("title").getAsString();
                if (title.endsWith("  ·  " + hash.substring(0,8))) {
                    String known = Changes.packVersion(hash);
                    title = "Exilecraft " + (known != null ? known : legacyLabel(title.substring(0,title.lastIndexOf("  ·  "))));
                }
                var instance = new Installed(dir, title, hash);
                if (instance.id().equals("Exilecraft-" + hash.substring(0,12))
                        && Files.isDirectory(instance.game(), NOFOLLOW_LINKS)) result.add(instance);
            }
        }
        result.sort(Comparator.comparingLong((Installed i) -> i.dir.resolve(RECEIPT).toFile().lastModified()).reversed());
        return result;
    }

    static final String ACTIVE = ".exilecraft-active", GOOD = ".exilecraft-known-good";

    static void point(Path root, String name, Installed i) throws IOException {
        Path temp = Files.createTempFile(root, ".pointer-", ".tmp");
        try {
            Files.writeString(temp, i.hash());
            Files.move(temp, root.resolve(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
    static Installed pointed(Target target, String file, List<Installed> all) throws IOException {
        Path pointer = target.instances().resolve(file);
        if (!Files.isRegularFile(pointer,NOFOLLOW_LINKS)) return null;
        String value = Files.readString(pointer);
        return all.stream().filter(i -> i.hash().equals(value)).findFirst().orElse(null);
    }
    @FunctionalInterface
    interface Change<T> { T apply() throws IOException; }

    /** Pointer changes and restores must never race a concurrent installer's offload pass. */
    static <T> T locked(Target target, Change<T> change) throws IOException {
        try (var channel = FileChannel.open(target.instances().resolve(".exilecraft.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Another install is in progress");
            return change.apply();
        } catch (java.nio.channels.OverlappingFileLockException busy) {
            throw new IOException("Another install is in progress", busy);
        }
    }

    static void markGood(Target target, Installed item) throws IOException {
        locked(target, () -> {
            if (!list(target).contains(item)) throw new IOException("Not an installed version");
            if (!Files.isRegularFile(item.game().resolve("mods/exile_core.jar"))) throw new IOException("Missing Exile Core");
            point(target.instances(),GOOD,item);
            return null;
        });
    }
    static Installed rollback(Target target) throws IOException {
        return locked(target, () -> rollbackLocked(target));
    }
    private static Installed rollbackLocked(Target target) throws IOException {
        target.requireClosed();
        var item = pointed(target,GOOD,list(target));
        if (item==null || !Files.isRegularFile(item.game().resolve("mods/exile_core.jar")))
            throw new IOException("No retained known-good build");
        target.register(item.game(),item.id(),item.title());
        ServerList.invite(target, item.game());
        point(target.instances(),ACTIVE,item);
        return item;
    }

    static void tree(Path from, Path to) throws IOException {
        if (!Files.exists(from, NOFOLLOW_LINKS)) return;
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            private Path out(Path path) { return to.resolve(from.relativize(path)); }
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attr) throws IOException {
                Files.createDirectories(out(dir));
                return FileVisitResult.CONTINUE;
            }
            public FileVisitResult visitFile(Path file, BasicFileAttributes attr) throws IOException {
                if (!attr.isRegularFile()) throw new IOException("Cannot migrate linked or special file " + file);
                Files.createDirectories(out(file).getParent());
                if (!Files.exists(out(file))) Files.copy(file, out(file), StandardCopyOption.COPY_ATTRIBUTES);
                if (attr.size() != Files.size(file) || !attr.lastModifiedTime().equals(Files.getLastModifiedTime(file)))
                    throw new IOException("File changed during copy: " + file);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static void cleanup(Path scratch) throws IOException {
        Files.walkFileTree(scratch, new SimpleFileVisitor<>() {
            public FileVisitResult visitFile(Path p, BasicFileAttributes attr) throws IOException {
                Files.delete(p);
                return FileVisitResult.CONTINUE;
            }
            public FileVisitResult postVisitDirectory(Path p, IOException failure) throws IOException {
                if (failure != null) throw failure;
                Files.delete(p);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static Installed install(Target target, Release release, Path migrate, boolean consent,
                             Consumer<String> progress) throws IOException, InterruptedException {
        target.requireClosed();
        target.preflight(consent);
        Path root = Files.createDirectories(target.instances());
        var dest = root.resolve(release.id());
        String title = "Exilecraft " + release.title().replaceAll("[\\p{Cntrl}\\\\]", " ");
        if (title.length() > 128) throw new IOException("Release title too long");
        try (var channel = FileChannel.open(root.resolve(".exilecraft.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Another install is in progress");
            var previous = list(target);
            for (var installed : previous) {
                if (installed.hash.equals(release.sha256())) {
                    target.register(installed.game(), installed.id(), installed.title());
                    ServerList.invite(target, installed.game());
                    point(root,ACTIVE,installed);
                    return installed;
                }
            }
            for (var archived : Offload.archived(target)) {
                if (archived.hash().equals(release.sha256())) return Offload.restoreLocked(target, archived, progress);
            }
            var active = pointed(target, ACTIVE, previous);
            if (Files.exists(dest, NOFOLLOW_LINKS)) throw new IOException("Unmanaged folder exists: " + dest);
            if (migrate != null && !Files.isDirectory(migrate, NOFOLLOW_LINKS))
                throw new IOException("Choose the old instance's game directory");
            Path stage = Files.createTempDirectory(root, ".install-");
            try {
                Path next = Files.createDirectory(stage.resolve("instance"));
                Path game = Files.createDirectory(next.resolve(".minecraft"));
                progress.accept("Verifying pack …");
                var reuse = new LinkedHashSet<Path>();
                if (migrate != null) reuse.add(migrate);
                previous.forEach(i -> reuse.add(i.game()));
                reuse.addAll(target.localGames());
                var pack = new Pack(game, root.resolve(".exilecraft-downloads"), List.copyOf(reuse), progress);
                if (release.delivery()==null) pack.install(release.verified(stage));
                else release.delivery().install(release,pack,next);
                if (migrate != null) {
                    for (String name : PLAYER) {
                        progress.accept("Copying " + name + " …");
                        Path source = migrate.resolve(name);
                        Path parent = source.getParent();
                        while (parent != null && !parent.equals(migrate)) {
                            if (Files.isSymbolicLink(parent)) throw new IOException("Cannot migrate linked directory " + parent);
                            parent = parent.getParent();
                        }
                        if (Files.exists(source) && stage.toRealPath().startsWith(source.toRealPath()))
                            throw new IOException("Migration includes the install directory");
                        tree(source, game.resolve(name));
                    }
                }
                target.requireClosed();
                ServerList.invite(target, game);
                target.ensureLoader(stage, consent, progress);
                // A folder picked manually outside this target may supply saves, never JVM arguments.
                var source = previous.stream().filter(i -> i.game().equals(migrate)).findFirst().orElse(null);
                if (source != null) {
                    Path index = source.dir().resolve(".content.json");
                    if (Files.exists(index, NOFOLLOW_LINKS) && (!Files.isRegularFile(index, NOFOLLOW_LINKS)
                            || !source.hash().equals(sha(index, "SHA-256")))) source = null;
                }
                if (target.prism()) target.prismConfig(next, title, source);
                var receipt = new HashMap<String,Object>();
                receipt.put("title", title);
                receipt.put("sha256", release.sha256());
                if (release.delivery() == null) receipt.put("localPack", true);
                Files.writeString(next.resolve(RECEIPT), JSON.toJson(receipt));
                target.requireClosed();
                Files.move(next, dest, StandardCopyOption.ATOMIC_MOVE);

                var installed = new Installed(dest, title, release.sha256());
                // Retry registration on next launch if the official launcher changed profiles mid-install.
                try {
                    target.register(installed.game(), installed.id(), title, source);
                } catch (IOException | RuntimeException failure) {
                    // Keep the previous pointer, never remove a world. Retain the new files outside discovery.
                    Files.move(dest,root.resolve(".unregistered-"+UUID.randomUUID()),StandardCopyOption.ATOMIC_MOVE);
                    throw failure;
                }
                point(root,ACTIVE,installed);
                pack.clearDownloads();
                Offload.afterInstall(target, installed, previous, active, migrate, progress);
                return installed;
            } finally { cleanup(stage); }
        }
    }
}
