package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.places.PlaceView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/** A local album for one player and server/save. A map label can be offset from the visitor's
 * position, especially on a small-scale sheet or a long river. Never match on text alone. */
final class PlaceAlbum {
    static final int LIMIT = 256;
    private record Entry(String id, int x, int z, Path path) {
        long distance(int a, int b) {
            long dx = (long) x - a, dz = (long) z - b;
            return dx * dx + dz * dz;
        }
    }

    private static final Pattern FILE = Pattern.compile("([a-f0-9-]{36})_(-?[0-9]{1,8})_(-?[0-9]{1,8})[.]png");
    private final List<Entry> entries = new ArrayList<>();
    private final Path directory;

    private static String hash(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)).toString();
    }

    PlaceAlbum(Path root, String scope) throws IOException {
        directory = root.resolve(hash(scope));
        if (Files.isSymbolicLink(root) || Files.isSymbolicLink(directory)) throw new IOException("Linked album");
        if (!Files.isDirectory(directory)) return;
        try (var files = Files.list(directory)) {
            for (Path path : files.limit(LIMIT).toList()) {
                var m = FILE.matcher(path.getFileName().toString());
                if (m.matches() && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    entries.add(new Entry(m.group(1), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), path));
                }
            }
        }
    }

    boolean full() { return entries.size() >= LIMIT; }

    Path nearest(PlaceView subject, int x, int z) {
        String id = subject.id();
        int reach = subject.kind().reach;
        return entries.stream().filter(e -> e.id.equals(id) && e.distance(x, z) <= reach * reach)
                .min(Comparator.comparingLong(e -> e.distance(x, z))).map(Entry::path).orElse(null);
    }

    static byte[] read(Path file) throws IOException {
        try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] png = in.readNBytes(PlaceView.MAX_BYTES + 1);
            if (!PlaceView.accepts(png)) throw new IOException("Invalid atlas view");
            return png;
        }
    }

    static boolean promote(Path file, byte[] before, byte[] candidate) throws IOException {
        if (!PlaceView.accepts(candidate) || !Arrays.equals(before, read(file))) return false;
        Path temp = Files.createTempFile(file.getParent(), "visit-", ".tmp");
        try {
            Files.write(temp, candidate);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Register only after the writer finishes. Never overwrite anyone's screenshot. */
    Path target(PlaceView subject, int x, int z) {
        return directory.resolve(subject.id() + "_" + x + "_" + z + ".png");
    }

    void remember(PlaceView subject, int x, int z) {
        entries.add(new Entry(subject.id(), x, z, target(subject, x, z)));
    }
}
