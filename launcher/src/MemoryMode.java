package exile;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Machine-local launch policy. The pack hash and game directory stay unchanged. */
enum MemoryMode {
    AUTO("Auto"), COMPACT("8 GB PC · Experimental"), STANDARD("Standard");

    private final String label;
    private static final long MIB = 1024L * 1024;
    private static final long PHYSICAL_MIB = systemMiB();
    static final String SUPPORT = "META-INF/exilecraft/compact-v1";
    private static final String NORMAL_JVM =
            "-XX:ReservedCodeCacheSize=512m -XX:+UseStringDeduplication -XX:SoftRefLRUPolicyMSPerMB=100";
    private static final String COMPACT_JVM =
            "-XX:ReservedCodeCacheSize=512m -XX:+UseStringDeduplication -XX:SoftRefLRUPolicyMSPerMB=10 " +
            "-XX:ActiveProcessorCount=4 -Dexilecraft.compact=true";

    MemoryMode(String label) { this.label = label; }

    static long systemMiB() {
        try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os)
                return os.getTotalMemorySize() / MIB;
        } catch (RuntimeException | LinkageError ignored) { /* A stripped-down launcher runtime may omit jdk.management. */ }
        return 0;
    }

    MemoryMode resolve(long physicalMiB) {
        if (this != AUTO) return this;
        return physicalMiB > 0 && physicalMiB <= 8192 ? COMPACT : STANDARD;
    }

    MemoryMode effective() { return resolve(PHYSICAL_MIB); }

    // Only the pack can provide compact rendering. Do not lower the heap on earlier releases.
    MemoryMode forGame(Path game) {
        if (effective() != COMPACT) return STANDARD;
        Path mod = game.resolve("mods/exile_core.jar");
        if (!Files.isRegularFile(mod, LinkOption.NOFOLLOW_LINKS)) return STANDARD;
        try (var jar = new ZipFile(mod.toFile())) {
            return jar.getEntry(SUPPORT) == null ? STANDARD : COMPACT;
        } catch (IOException unavailable) {
            return STANDARD;
        }
    }

    boolean unknown() { return this == AUTO && PHYSICAL_MIB == 0; }
    String display(long physicalMiB) {
        if (this != AUTO) return label;
        return physicalMiB == 0 ? "Auto · Unknown" : label + " · " + resolve(physicalMiB).label;
    }
    public String toString() { return display(PHYSICAL_MIB); }
    String description() {
        if (unknown()) return "RAM unavailable · keeps existing settings, new profiles use Standard";
        return effective()==COMPACT ? "Experimental · 4 GiB Java heap for multiplayer on an 8 GB PC"
                                    : "Standard · 8 GiB Java heap";
    }
    String jvm() { return effective()==COMPACT ? COMPACT_JVM : NORMAL_JVM; }
    String official() { return (effective()==COMPACT ? "-Xmx4G " : "-Xmx8G ") + jvm(); }
    int maxMiB() { return effective()==COMPACT ? 4096 : 8192; }
    int minMiB() { return effective()==COMPACT ? 512 : 1024; }

    // Only migrate settings the launcher still owns. Respect player-edited flags and memory overrides.
    boolean generated(String args) { return STANDARD.official().equals(args) || COMPACT.official().equals(args); }

    String prismSettings() {
        return "OverrideMemory=true\nMinMemAlloc=" + minMiB() + "\nMaxMemAlloc=" + maxMiB()
                + "\nOverrideJavaArgs=true\nJvmArgs=" + jvm() + "\n";
    }

    boolean matchesPrism(String before) {
        var lines = before.lines().toList();
        for (String line : prismSettings().lines().toList()) {
            String key = line.substring(0, line.indexOf('=') + 1);
            if (!lines.contains(line) || lines.stream().filter(s -> s.startsWith(key)).count() != 1) return false;
        }
        return true;
    }

    String updatePrism(String before) {
        for (var from : List.of(STANDARD,COMPACT)) {
            if (from==effective()) continue;
            var keys=from.prismSettings().lines().toList();
            var replacement=prismSettings().lines().toList();
            if (!from.matchesPrism(before)) continue;
            for (int i=0;i<keys.size();i++)
                before=before.replaceFirst("(?m)^"+Pattern.quote(keys.get(i))+"$",replacement.get(i));
            return before;
        }
        return before;
    }

    static MemoryMode read(Path path) {
        if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            try {
                if (Files.size(path)<32) return valueOf(Files.readString(path).strip());
            } catch (IOException | IllegalArgumentException ignored) { /* Invalid preference. */ }
        }
        return AUTO;
    }
    void save(Path path) throws IOException {
        Path folder=Files.createDirectories(path.getParent());
        Path temp=Files.createTempFile(folder,"memory-",".tmp");
        try {
            Files.writeString(temp,name());
            Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
}
