import cpw.mods.jarhandling.JarContents;
import cpw.mods.niofs.union.UnionFileSystemProvider;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.spi.FileSystemProvider;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.ServiceLoader;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.moddiscovery.locators.JarInJarDependencyLocator;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;

/** Offline Java 21 comparison of installed nested JARs. Run once per JVM as in docs/compact-archives.md. */
public final class CheckCompactArchives extends JarInJarDependencyLocator {
    private static final List<JarContents> OPEN = new ArrayList<>();
    private static int files, classes, overlays, backed;

    private static final com.sun.management.ThreadMXBean STATS =
            ManagementFactory.getPlatformMXBean(com.sun.management.ThreadMXBean.class);

    private static long descriptors() {
        return ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.UnixOperatingSystemMXBean unix
                ? unix.getOpenFileDescriptorCount() : -1;
    }

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static IModFile parent(Path root) {
        return (IModFile) Proxy.newProxyInstance(CheckCompactArchives.class.getClassLoader(),
                new Class<?>[]{IModFile.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findResource" -> root.resolve(String.join("/", (String[]) args[0]));
                    case "getFileName", "toString" -> "fixture.jar";
                    case "getFilePath" -> root;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static IDiscoveryPipeline capture() {
        return (IDiscoveryPipeline) Proxy.newProxyInstance(CheckCompactArchives.class.getClassLoader(),
                new Class<?>[]{IDiscoveryPipeline.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("readModFile")) throw new AssertionError(method.getName());
                    OPEN.add((JarContents) args[0]);
                    return null;
                });
    }

    private static void check(JarContents jar, Path original, MessageDigest digest) throws Exception {
        Path root = jar.getPrimaryPath();
        if (root.toUri().toString().contains("exilecraft-archive-")) backed++;
        if (Files.mismatch(original, Path.of(root.toUri())) != -1 || Files.mismatch(original, root) != -1)
            throw new AssertionError("Archive round trip failed for " + original.getFileName());
        digest.update(new TreeSet<>(jar.getPackages()).toString().getBytes(StandardCharsets.UTF_8));
        for (var svc : jar.getMetaInfServices()) digest.update(svc.toString().getBytes(StandardCharsets.UTF_8));
        try (var zip = new ZipInputStream(Files.newInputStream(original))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                byte[] raw = zip.readAllBytes();
                if (!Arrays.equals(raw, Files.readAllBytes(root.resolve(name)))) throw new AssertionError(name);
                // A multi-release JAR can legitimately expose a different class for the running JVM.
                byte[] selected = Files.readAllBytes(Path.of(jar.findFile(name).orElseThrow()));
                if (!Arrays.equals(selected, raw)) overlays++;
                if (name.endsWith(".class")) classes++;
                files++;
                digest.update(name.getBytes(StandardCharsets.UTF_8));
                digest.update(selected);
            }
        }
    }

    // Record class totals in this offline test JVM only. Never inspect another process.
    private static long arrays() throws Exception {
        Path dest = Files.createTempFile(Path.of("."), "totals-", ".jfr");
        try (Recording recording = new Recording()) {
            recording.enable("jdk.ObjectCountAfterGC");
            recording.start();
            System.gc();
            recording.stop();
            recording.dump(dest);
            long total = -1;
            for (var event : RecordingFile.readAllEvents(dest)) {
                if ("jdk.ObjectCountAfterGC".equals(event.getEventType().getName())
                        && "[B".equals(event.getClass("objectClass").getName()))
                    total = event.getLong("totalSize");
            }
            if (total < 0) throw new AssertionError("No byte-array count");
            return total;
        } finally {
            Files.deleteIfExists(dest);
        }
    }

    public static void main(String[] args) throws Exception {
        // No launch handler runs in this isolated JVM. Supply only its two discovery flags.
        var dist = FMLLoader.class.getDeclaredField("dist");
        var production = FMLLoader.class.getDeclaredField("production");
        dist.setAccessible(true);
        production.setAccessible(true);
        dist.set(null, Dist.valueOf(System.getProperty("fixture.dist", "CLIENT")));
        production.setBoolean(null, Boolean.parseBoolean(System.getProperty("fixture.production", "true")));
        var provider = (UnionFileSystemProvider) FileSystemProvider.installedProviders().stream()
                .filter(p -> p.getScheme().equals("union")).findFirst().orElseThrow();
        var service = ServiceLoader.load(IDependencyLocator.class).stream()
                .filter(p -> p.type().getName().equals("com.cybersicilian.exile_earlywindow.CompactArchives"))
                .findFirst().orElseThrow().get();
        var loader = new CheckCompactArchives();
        if (service.getPriority() <= loader.getPriority()) throw new AssertionError("Discovery order");
        var pipeline = capture();
        var mods = new ArrayList<IModFile>();
        var jars = new ArrayList<Path>();
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip = new ZipFile(path.toFile())) {
                    if (zip.getEntry("META-INF/jarjar/metadata.json") == null) continue;
                }
                var root = provider.newFileSystem(null, new Path[]{path}).getPath("/");
                mods.add(parent(root));
                try (var entries = Files.list(root.resolve("META-INF/jarjar"))) {
                    entries.filter(p -> p.toString().endsWith(".jar")).sorted().forEach(jars::add);
                }
            }
        }
        boolean measure = Boolean.getBoolean("measureArrays");
        long arraysBefore = measure ? arrays() : 0;
        long before = used();
        long allocated = STATS.getCurrentThreadAllocatedBytes(), cpu = STATS.getCurrentThreadCpuTime();
        long start = System.nanoTime();
        service.scanMods(List.copyOf(mods), pipeline);
        long elapsed = (System.nanoTime() - start) / 1_000_000;
        long bytes = STATS.getCurrentThreadAllocatedBytes() - allocated;
        System.out.printf("stage ms=%d cpu=%.2fms allocated=%.3fMiB%n", elapsed,
                (STATS.getCurrentThreadCpuTime() - cpu) / 1e6, bytes / 1048576.);
        var digest = MessageDigest.getInstance("SHA-256");
        for (var path : jars) {
            loader.loadModFileFrom(parent(path.getFileSystem().getPath("/")),
                    Path.of("META-INF/jarjar/" + path.getFileName()), pipeline);
            check(OPEN.getLast(), path, digest);
        }
        String hash = HexFormat.of().formatHex(digest.digest());
        long delta = used() - before;
        System.out.println("open descriptors=" + descriptors());
        if (measure) System.out.printf("byte arrays %.2f MiB delta%n", (arrays() - arraysBefore) / 1048576.);
        System.out.printf("archives=%d staged=%d entries=%d classes=%d overlays=%d heap=%.2f MiB hash=%s%n",
                OPEN.size(), backed, files, classes, overlays, delta / 1048576., hash);
        if (args.length > 3 && backed != Integer.parseInt(args[3]))
            throw new AssertionError("Unexpected staged count: " + backed);
        if (files == 0 || OPEN.size() != jars.size() || (backed > 0) != Boolean.parseBoolean(args[1]))
            throw new AssertionError("Unexpected inventory or backing");
        if (args.length > 2 && !hash.equals(args[2])) throw new AssertionError("Lookup results differ");
    }
}
