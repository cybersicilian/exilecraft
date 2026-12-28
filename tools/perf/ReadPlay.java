import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/** Bounded-memory, allowlisted projection of a saved JFR file for play.py. Never attaches to a JVM. */
public final class ReadPlay {
    private static final BufferedWriter OUT = new BufferedWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected a recording");
        try (var in = new RecordingFile(Path.of(args[0]))) {
            while (in.hasMoreEvents()) write(in.readEvent());
        }
        OUT.flush();
    }

    private static void write(RecordedEvent e) throws IOException {
        var stamp = e.getStartTime();
        long ns = stamp.getEpochSecond() * 1_000_000_000L + stamp.getNano();
        switch (e.getEventType().getName()) {
            case "exilecraft.ClientFrame" -> row("frame", ns, e.getLong("sequence"), e.getLong("clockNanos"),
                    e.getInt("visit"), e.getString("scene"), e.getBoolean("active"), e.getBoolean("focused"),
                    e.getString("world"), e.getBoolean("alive"), e.getBoolean("moving"), e.getBoolean("hud"),
                    e.getInt("width"), e.getInt("height"), e.getInt("camera"), e.getInt("distance"),
                    e.getInt("limit"), e.getBoolean("vsync"));
            case "exilecraft.ClientState" -> {
                if (e.hasField("attribution"))
                    row("runtime", ns, e.getString("javaVersion"), e.getBoolean("attribution"));
                row("state", ns, e.getLong("sequence"), e.getLong("pid"),
                    e.getLong("processStart"), e.getLong("heapLimit"), e.getLong("heapUsed"), e.getLong("heapCommitted"),
                    e.getInt("processors"), e.getBoolean("compact"), e.getInt("entities"), e.getInt("sections"),
                    e.getString("shaders"), e.getString("graphics"), e.getLong("renderCpuNanos"), e.getLong("renderAllocatedBytes"), e.getLong("serverTickNanos"), e.getString("mods"));
            }
            case "jdk.DataLoss" -> row("loss", ns, e.getLong("amount"));
            case "jdk.SystemGC" -> row("forced", ns);
            case "jdk.GCPhasePause" -> row("pause", ns, e.getDuration().toNanos());
            case "jdk.GarbageCollection" -> row("gc", ns, e.getString("name"), e.getString("cause"));
            case "jdk.GCHeapSummary" -> {
                if ("After GC".equals(e.getString("when")))
                    row("heap", ns, e.getLong("heapUsed"), e.getLong("heapSpace.committedSize"));
            }
            case "jdk.MetaspaceSummary" -> {
                if ("After GC".equals(e.getString("when")))
                    row("metaspace", ns, e.getLong("metaspace.used"), e.getLong("metaspace.committed"));
            }
            case "jdk.NativeMemoryUsage" -> row("native", ns, e.getString("type"), e.getLong("committed"));
            case "jdk.NativeMemoryUsageTotal" -> row("native", ns, "JVM total", e.getLong("committed"));
            case "jdk.DirectBufferStatistics" -> row("direct", ns, e.getLong("memoryUsed"));
            case "jdk.ClassLoadingStatistics" -> row("classes", ns, e.getLong("loadedClassCount"), e.getLong("unloadedClassCount"));
            case "jdk.CodeCacheStatistics" -> row("code", ns, e.getString("codeBlobType"),
                    e.getLong("reservedTopAddress") - e.getLong("startAddress") - e.getLong("unallocatedCapacity"));
            default -> { }
        }
    }

    private static void row(String kind, Object... values) throws IOException {
        OUT.write(kind);
        for (Object field : values) {
            String value = String.valueOf(field);
            if (value.indexOf('\t') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0)
                throw new IOException("Invalid record");
            OUT.write('\t');
            OUT.write(value);
        }
        OUT.newLine();
    }
}
