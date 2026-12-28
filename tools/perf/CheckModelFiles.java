import com.cybersicilian.exile_core.client.perf.ModelFiles;
import cpw.mods.niofs.union.UnionFileSystemProvider;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.resources.*;

/** Offline, Java 21. Replay the same frozen model listing before and after indexing. */
public final class CheckModelFiles {
    private static Map<ResourceLocation, Resource> listing;

    private static long used() throws Exception {
        var bean = ManagementFactory.getMemoryMXBean();
        for (int i = 0; i < 6; i++) {
            System.gc();
            Thread.sleep(180);
        }
        return bean.getHeapMemoryUsage().getUsed();
    }

    private static PathPackResources pack(Path root, String label) {
        return new PathPackResources(new PackLocationInfo(label, null, null, Optional.empty()), root);
    }

    private static void list(Path assets, String name, Map<ResourceLocation, Resource> out) throws Exception {
        var pack = pack(assets.getParent(), name);
        try (var dirs = Files.list(assets)) {
            for (Path dir : dirs.sorted().toList()) {
                String ns = dir.getFileName().toString();
                if (!Files.isDirectory(dir.resolve("models")) || !ResourceLocation.isValidNamespace(ns)) continue;
                var manager = new FallbackResourceManager(PackType.CLIENT_RESOURCES, ns);
                manager.push(pack);
                out.putAll(manager.listResources("models", id -> id.getPath().endsWith(".json")));
            }
        }
    }

    private static void load(List<FileSystem> jars, Path generated, boolean compact) throws Exception {
        var source = new HashMap<ResourceLocation, Resource>();
        int i = 0;
        for (var jar : jars) list(jar.getPath("/assets"), "jar-" + i++, source);
        int n = source.size();
        list(generated, "generated", source);
        if (n < 5000 || source.size() - n < 5000) throw new AssertionError("missing fixtures");
        var frozen = Map.copyOf(source);
        long t = System.nanoTime();
        listing = compact ? ModelFiles.compact(frozen) : frozen;
        long elapsed = System.nanoTime() - t;
        System.out.printf("jars=%d generated=%d indexed=%s indexMs=%.1f%n",
                n, listing.size() - n, listing != frozen, elapsed / 1e6);
        if (compact && listing == frozen) throw new AssertionError("no compact suppliers");
        if (compact && !Arrays.equals(frozen.keySet().toArray(), listing.keySet().toArray()))
            throw new AssertionError("order changed");
    }

    private static void verify() throws Exception {
        var sorted = new TreeSet<>(listing.keySet());
        if (sorted.size() != listing.size()) throw new AssertionError();
        var digest = MessageDigest.getInstance("SHA-256");
        long bytes = 0;
        for (var id : sorted) {
            digest.update(id.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var resource = listing.get(id);
            try (var input = resource.open()) {
                byte[] data = input.readAllBytes();
                digest.update(data);
                bytes += data.length;
            }
        }
        System.out.printf("entries=%d bytes=%d sha256=%s%n", sorted.size(), bytes,
                HexFormat.of().formatHex(digest.digest()));
    }

    public static void main(String[] args) throws Exception {
        var game = Path.of(args[0]);
        var provider = new UnionFileSystemProvider();
        var jars = new ArrayList<FileSystem>();
        try (var files = Files.list(game.resolve("mods"))) {
            for (var jar : files.sorted().toList()) {
                if (!jar.getFileName().toString().matches("(chipped-.*|mcw-.*|exile_core)\\.jar")) continue;
                jars.add(provider.newFileSystem(null, new Path[]{jar}));
            }
        }
        try {
            var generated = game.resolve("dynamic-resource-pack-cache/everycomp-dynamic_resources/assets");
            long start = used();
            load(jars, generated, Boolean.parseBoolean(args[1]));
            long end = used();
            System.out.printf("start=%d end=%d retained=%d%n", start, end, end - start);
            if (args.length > 2) verify();
        } finally {
            for (var jar : jars) jar.close();
        }
    }
}
