package com.cybersicilian.exile_earlywindow;

import cpw.mods.niofs.union.UnionFileSystemProvider;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.regex.Pattern;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.jarjar.metadata.MetadataIOHandler;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FML 4.0.45 opens each nested JAR through JarJarFileSystems 0.4.1. ZipFS reads a nested
 * archive into a byte array per open channel. Give large entries a file-backed channel before
 * discovery. FML still handles selection, verification, parent tracking and loading (#3709).
 */
public final class CompactArchives implements IDependencyLocator {
    private static final Logger LOG = LoggerFactory.getLogger(CompactArchives.class);
    private static final Pattern ENTRY = Pattern.compile("META-INF/jarjar/[a-zA-Z0-9_][a-zA-Z0-9_.+-]*\\.jar");
    private static final long BUDGET = 128L << 20;

    // Each extra staged JAR can cost two open descriptors. Preserve the older
    // limits on Unix unless there is headroom for both staging and gameplay.
    record Limits(int count, long minimum) {}

    static Limits limits(long spareDescriptors) {
        if (spareDescriptors >= 2048) return new Limits(128, 64L << 10);
        if (spareDescriptors >= 1024) return new Limits(96, 128L << 10);
        return new Limits(64, 512L << 10);
    }

    private static Limits limits() {
        if (File.separatorChar == '\\') return limits(Long.MAX_VALUE);
        try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.UnixOperatingSystemMXBean os)
                return limits(os.getMaxFileDescriptorCount() - os.getOpenFileDescriptorCount());
        } catch (RuntimeException | LinkageError unavailable) {
            // Keep the smallest plan if the operating system cannot report limits.
        }
        return limits(0);
    }

    private record Candidate(UnionFileSystemProvider provider, Path jar, long size) {}

    @Override public int getPriority() { return DEFAULT_PRIORITY + 1; }

    @Override public void scanMods(List<IModFile> mods, IDiscoveryPipeline pipeline) {
        // The service jar can also be present on a server. Only use the pinned production
        // client loader, regardless of graphics profile. FML sets both fields before scanning.
        if (FMLLoader.getDist() != Dist.CLIENT || !FMLLoader.isProduction()
                || !Boolean.parseBoolean(System.getProperty("exilecraft.optimize.archives", "true"))
                || Boolean.getBoolean("exilecraft.keepNestedArchives")) return;
        // Bound the plan even with extra mods. Small dependencies discovered early
        // must never crowd out the large archives that dominate retained heap.
        var limits = limits();
        var bySize = Comparator.comparingLong(Candidate::size);
        var largest = new PriorityQueue<>(bySize);
        for (var mod : mods) {
            try {
                Path meta = mod.findResource("META-INF/jarjar/metadata.json");
                if (!(meta.getFileSystem().provider() instanceof UnionFileSystemProvider provider)
                        || !Files.isRegularFile(meta)) continue;
                try (var in = Files.newInputStream(meta)) {
                    var metadata = MetadataIOHandler.fromStream(in);
                    if (metadata.isEmpty()) continue;
                    for (var entry : metadata.get().jars()) {
                        if (!ENTRY.matcher(entry.path()).matches()) continue;
                        Path jar = mod.findResource(entry.path());
                        if (!Files.isRegularFile(jar)) continue;
                        long size = Files.size(jar);
                        if (size < limits.minimum() || size > BUDGET) continue;
                        largest.add(new Candidate(provider, jar, size));
                        if (largest.size() > limits.count()) largest.remove();
                    }
                }
            } catch (IOException | RuntimeException e) {
                LOG.debug("Using normal nested archive discovery", e);
            }
        }
        if (largest.isEmpty()) return;
        long available = BUDGET;
        int count = 0;
        var copy = new ArchiveCopy();
        for (var entry : largest.stream().sorted(bySize.reversed()).toList()) {
            if (entry.size() > available) continue;
            available -= entry.size();
            try {
                if (stage(entry.provider(), entry.jar(), entry.size(), copy)) count++;
            } catch (IOException | RuntimeException e) {
                LOG.debug("Using normal nested archive discovery", e);
            }
        }
        LOG.info("Client prepared {} file-backed nested archives", count);
    }

    private static URI key(Path path) {
        return URI.create("jij:" + path.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
    }

    // Files.newInputStream and Files.mismatch on a UnionPath each inflate the entire
    // nested entry into a new ZipFS byte channel. Rewind one snapshot instead. Only
    // these two scratch buffers survive an entry, scoped to one discovery pass.
    static final class ArchiveCopy {
        private final byte[] expected = new byte[32768];
        private final byte[] actual = new byte[expected.length];

        boolean write(InputStream in, Path file, long size) throws IOException {
            try (var out = Files.newOutputStream(file)) {
                for (int n; (n = in.read(expected)) != -1;) {
                    if ((size -= n) < 0) return false;
                    out.write(expected, 0, n);
                }
            }
            return size == 0;
        }

        boolean matches(SeekableByteChannel source, Path file, long size) throws IOException {
            var in = Channels.newInputStream(source.position(0));
            try (var check = Files.newInputStream(file)) {
                while (size > 0) {
                    int n = (int) Math.min(size, expected.length);
                    if (in.readNBytes(expected, 0, n) != n || check.readNBytes(actual, 0, n) != n
                            || !Arrays.equals(expected, 0, n, actual, 0, n)) return false;
                    size -= n;
                }
                return in.read() == -1 && check.read() == -1;
            }
        }
    }

    private static boolean stage(UnionFileSystemProvider provider, Path source, long size, ArchiveCopy copy)
            throws IOException {
        URI original = key(source);
        if (original.toString().contains("~")) return false;
        // Never reuse executable bytes from a previous launch. Keep the original basename
        // (automatic module names) and use a private, unique directory even for duplicates.
        Path dir = Files.createTempDirectory("exilecraft-archive-").toRealPath();
        dir.toFile().deleteOnExit();
        if (dir.toString().contains("~") || Files.getFileStore(dir).getUsableSpace() < BUDGET * 2) return false;
        Path file = dir.resolve(source.getFileName().toString());
        Files.createFile(file);
        file.toFile().deleteOnExit();
        var before = Files.readAttributes(source, BasicFileAttributes.class);
        if (!before.isRegularFile() || before.size() != size) return false;
        Map<String, Path> env;
        try (var snapshot = Files.newByteChannel(source)) {
            if (!copy.write(Channels.newInputStream(snapshot), file, size)
                    || !copy.matches(snapshot, file, size)) return false;
            // Keep a UnionPath like the original. Check the published URI before
            // registering the original lookup key. Never share identities across mods.
            Path staged = provider.newFileSystem(null, new Path[]{dir}).getPath("/" + file.getFileName());
            env = Map.of("packagePath", staged);
            URI published = key(staged);
            if (published.toString().contains("~")) return false;
            var alias = FileSystems.newFileSystem(published, env);
            if (!copy.matches(snapshot, Path.of(alias.getPath("/").toUri()), size)) return false;
        }
        var after = Files.readAttributes(source, BasicFileAttributes.class);
        if (!after.isRegularFile() || after.size() != size || !before.lastModifiedTime().equals(after.lastModifiedTime())
                || !Objects.equals(before.fileKey(), after.fileKey())) return false;
        FileSystems.newFileSystem(original, env);
        return true;
    }
}
