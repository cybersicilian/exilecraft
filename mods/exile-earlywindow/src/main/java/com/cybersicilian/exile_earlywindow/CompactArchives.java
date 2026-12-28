package com.cybersicilian.exile_earlywindow;

import cpw.mods.niofs.union.UnionFileSystemProvider;
import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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

    // On Unix each extra staged JAR can cost two open descriptors. Keep .7 limits
    // when the process has little headroom for the rest of startup and gameplay.
    private static boolean canExpand() {
        if (File.separatorChar == '\\') return true;
        try {
            return ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.UnixOperatingSystemMXBean os
                    && os.getMaxFileDescriptorCount() - os.getOpenFileDescriptorCount() >= 1024;
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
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
        boolean expanded = canExpand();
        int limit = expanded ? 96 : 64;
        long minimum = (expanded ? 128L : 512L) << 10;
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
                        if (size < minimum || size > BUDGET) continue;
                        largest.add(new Candidate(provider, jar, size));
                        if (largest.size() > limit) largest.remove();
                    }
                }
            } catch (IOException | RuntimeException e) {
                LOG.debug("Using normal nested archive discovery", e);
            }
        }
        long available = BUDGET;
        int count = 0;
        for (var entry : largest.stream().sorted(bySize.reversed()).toList()) {
            if (entry.size() > available) continue;
            available -= entry.size();
            try {
                if (stage(entry.provider(), entry.jar(), entry.size())) count++;
            } catch (IOException | RuntimeException e) {
                LOG.debug("Using normal nested archive discovery", e);
            }
        }
        LOG.info("Client prepared {} file-backed nested archives", count);
    }

    private static URI key(Path path) {
        return URI.create("jij:" + path.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
    }

    private static boolean stage(UnionFileSystemProvider provider, Path source, long size) throws IOException {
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
        try (var in = Files.newInputStream(source); var out = Files.newOutputStream(file)) {
            long remaining = size;
            byte[] buffer = new byte[32768];
            for (int n; (n = in.read(buffer)) != -1;) {
                if ((remaining -= n) < 0) return false;
                out.write(buffer, 0, n);
            }
            if (remaining != 0) return false;
        }
        if (Files.mismatch(source, file) != -1) return false;
        // Keep a UnionPath like the original. Both the published URI and FML's lookup URI
        // must resolve. JarJar reuses the first filesystem opened for each key.
        Path staged = provider.newFileSystem(null, new Path[]{dir}).getPath("/" + file.getFileName());
        var env = Map.of("packagePath", staged);
        if (key(staged).toString().contains("~")) return false;
        var alias = FileSystems.newFileSystem(key(staged), env);
        if (Files.mismatch(source, Path.of(alias.getPath("/").toUri())) != -1) return false;
        FileSystems.newFileSystem(original, env);
        return true;
    }
}
