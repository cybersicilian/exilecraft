package com.cybersicilian.exile_earlywindow;

import cpw.mods.niofs.union.UnionFileSystemProvider;
import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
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

    @Override public int getPriority() { return DEFAULT_PRIORITY + 1; }

    @Override public void scanMods(List<IModFile> mods, IDiscoveryPipeline pipeline) {
        if (!Boolean.getBoolean("exilecraft.compact") || Boolean.getBoolean("exilecraft.keepNestedArchives")) return;
        long available = BUDGET;
        int count = 0;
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
                        if (size < 512 * 1024 || size > available || count >= 64) continue;
                        available -= size;
                        if (stage(provider, jar, size)) count++;
                    }
                }
            } catch (IOException | RuntimeException e) {
                LOG.debug("Using normal nested archive discovery", e);
            }
        }
        LOG.info("Compact prepared {} file-backed nested archives", count);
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
