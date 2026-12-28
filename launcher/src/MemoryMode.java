package exile;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.zip.ZipFile;

/** Machine-local launch policy. The pack hash and game directory stay unchanged. */
enum MemoryMode {
    AUTO("Auto"), COMPACT("8 GB PC · Experimental"), STANDARD("Standard");

    private final String label;
    private static final long MIB = 1024L * 1024;
    private static final long PHYSICAL_MIB = systemMiB();
    static final String SUPPORT = "META-INF/exilecraft/compact-v1";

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
        return Support.inspect(game).compact() ? COMPACT : STANDARD;
    }
    // Read the markers together. An incomplete capability chain must never unpack a group
    // or lower the heap on a build that does not advertise Compact.
    record Support(boolean compact, boolean tuning, boolean features) {
        static final Support NONE=new Support(false,false,false);
        static Support inspect(Path game) {
            Path mod=game.resolve("mods/exile_core.jar");
            if (!Files.isRegularFile(mod,LinkOption.NOFOLLOW_LINKS)) return NONE;
            try (var jar=new ZipFile(mod.toFile())) {
                if (jar.getEntry(SUPPORT)==null) return NONE;
                boolean tuning=jar.getEntry(Target.TUNING)!=null;
                return new Support(true,tuning,tuning && jar.getEntry(ClientFeatures.SUPPORT)!=null);
            } catch (IOException unavailable) {
                return NONE;
            }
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
    String jvm() { return jvm(Optimization.Flags.EMPTY); }
    String jvm(Optimization.Flags tuning) {
        var settings=tuning.flags();
        boolean compact=effective()==COMPACT;
        return "-XX:ReservedCodeCacheSize=512m"
                + (settings.getOrDefault(Optimization.STRINGS,true) ? " -XX:+UseStringDeduplication" : " -XX:-UseStringDeduplication")
                + " -XX:SoftRefLRUPolicyMSPerMB=" + (settings.getOrDefault(Optimization.SOFT,compact) ? "10" : "100")
                + (settings.getOrDefault(Optimization.WORKERS,compact) ? " -XX:ActiveProcessorCount=4" : "")
                + (compact ? " -Dexilecraft.compact=true" : "");
    }
    String official() { return (effective()==COMPACT ? "-Xmx4G " : "-Xmx8G ") + jvm(); }
    int maxMiB() { return effective()==COMPACT ? 4096 : 8192; }
    int minMiB() { return effective()==COMPACT ? 512 : 1024; }

    boolean generated(String args) { return HeapLimit.generated(args); }
    String prismSettings() { return new HeapLimit(this,0).prismSettings(); }
    boolean matchesPrism(String before) { return new HeapLimit(this,0).matchesPrism(before); }
    String updatePrism(String before) { return new HeapLimit(this,0).updatePrism(before); }

    static MemoryMode read(Path path) {
        if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            try {
                if (Files.size(path)<32) return valueOf(Files.readString(path).strip());
            } catch (IOException | IllegalArgumentException ignored) { /* Invalid preference. */ }
        }
        return AUTO;
    }
    void save(Path path) throws IOException { write(path,name()); }
    static void write(Path path,String value) throws IOException {
        Path folder=Files.createDirectories(path.getParent());
        Path temp=Files.createTempFile(folder,"memory-",".tmp");
        try {
            Files.writeString(temp,value);
            Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
}
