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
            "servers.dat", "servers.dat_old", "journeymap", "XaeroWorldMap", "XaeroWaypoints", "xaero",
            "resourcepacks", "shaderpacks");
    record Installed(Path dir, String title, String hash) {
        Path game() { return dir.resolve(".minecraft"); }
        String id() { return dir.getFileName().toString(); }
        public String toString() { return title; }
    }

    static List<Installed> list(Target target) throws IOException {
        var result = new ArrayList<Installed>();
        Path root = target.instances();
        if (!Files.isDirectory(root)) return result;
        try (var paths = Files.list(root)) {
            for (Path dir : paths.filter(p -> p.getFileName().toString().matches("Exilecraft-[0-9a-f]{12}")).toList()) {
                Path marker = dir.resolve(RECEIPT);
                if (!Files.isDirectory(dir, NOFOLLOW_LINKS) || !Files.isRegularFile(marker, NOFOLLOW_LINKS)) continue;
                var data = parse(Files.newInputStream(marker), 65536);
                String hash = data.get("sha256").getAsString();
                var instance = new Installed(dir, data.get("title").getAsString(), hash);
                if (hash.matches("[0-9a-f]{64}") && instance.id().equals("Exilecraft-" + hash.substring(0,12))
                        && Files.isDirectory(instance.game(), NOFOLLOW_LINKS)) result.add(instance);
            }
        }
        result.sort(Comparator.comparingLong((Installed i) -> i.dir.resolve(RECEIPT).toFile().lastModified()).reversed());
        return result;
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
        String title = "Exilecraft " + release.label().replaceAll("[\\p{Cntrl}\\\\]", " ");
        if (title.length() > 128) throw new IOException("Release title too long");
        try (var channel = FileChannel.open(root.resolve(".exilecraft.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Another install is in progress");
            var previous = list(target);
            for (var installed : previous) {
                if (installed.hash.equals(release.sha256())) {
                    target.register(installed.game(), installed.id(), installed.title());
                    return installed;
                }
            }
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
                pack.install(release.verified(stage));
                if (migrate != null) {
                    for (String name : PLAYER) {
                        progress.accept("Copying " + name + " …");
                        Path source = migrate.resolve(name);
                        if (Files.exists(source) && stage.toRealPath().startsWith(source.toRealPath()))
                            throw new IOException("Migration includes the install directory");
                        tree(source, game.resolve(name));
                    }
                }
                target.requireClosed();
                target.ensureLoader(stage, consent, progress);
                if (target.prism()) target.prismConfig(next, title);
                Files.writeString(next.resolve(RECEIPT), JSON.toJson(Map.of("title",title,"sha256",release.sha256())));
                target.requireClosed();
                Files.move(next, dest, StandardCopyOption.ATOMIC_MOVE);
                pack.clearDownloads();
                var installed = new Installed(dest, title, release.sha256());
                // Retry registration on next launch if the official launcher changed profiles mid-install.
                target.register(installed.game(), installed.id(), title);
                return installed;
            } finally { cleanup(stage); }
        }
    }
}
