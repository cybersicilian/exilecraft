import com.sun.management.ThreadMXBean;
import java.io.File;
import java.lang.invoke.MethodHandle;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Alternate two real transformed controllers on one thread, sharing the same input and JVM settings. */
public final class CheckPlaybackPair {
    private static final ThreadMXBean STATS = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);

    private static URLClassLoader classes(String path) throws Exception {
        var entries = path.split(File.pathSeparator);
        var urls = new URL[entries.length];
        for (int i = 0; i < urls.length; i++) urls[i] = Path.of(entries[i]).toUri().toURL();
        return new URLClassLoader(urls, ClassLoader.getPlatformClassLoader());
    }

    private static MethodHandle load(ClassLoader loader, Path path, boolean queues) throws Exception {
        var thread = Thread.currentThread();
        var old = thread.getContextClassLoader();
        try {
            thread.setContextClassLoader(loader);
            var fixture = loader.loadClass("CheckPlayback");
            if (queues) return (MethodHandle) fixture.getMethod("prepareQueue", Path.class)
                    .invoke(null, path);
            return (MethodHandle) fixture.getMethod("prepare", Path.class).invoke(null, path);
        } finally {
            thread.setContextClassLoader(old);
        }
    }

    public static void main(String[] args) throws Throwable {
        if (!CheckPlaybackPair.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
        Path input = Path.of(args[0]);
        boolean compact = Boolean.getBoolean("exilecraft.compact");
        boolean queues = args[3].equals("--queues");
        boolean frontier = !Files.isDirectory(input);
        try (var previous = classes(args[1]); var current = classes(args[2])) {
            var runs = new MethodHandle[2];
            int first = compact ? 1 : 0;
            for (int i : new int[]{first, 1 - first})
                runs[i] = load(i == 0 ? previous : current, input, queues);
            System.gc();
            for (int mode = queues ? 3 : 0; mode < (queues ? 4 : 3); mode++) {
                long expected = mode == 0 ? (frontier ? 0x0440d0c8d178f60eL : 0xaf921a0bf5d89b40L)
                        : (frontier ? 0x9d3f77e91ad9cf56L : 0x2307ae05cc0e2208L);
                if (queues) expected = frontier ? 0x27485c5e29d3c8a3L : 0x1f7c8017ae12b1a2L;
                for (int pair = -4; pair < 10; pair++) {
                    for (int n = 0; n < 2; n++) {
                        int i = (pair & 1) ^ n ^ first;
                        long at = STATS.getCurrentThreadAllocatedBytes(), cpu = STATS.getCurrentThreadCpuTime();
                        long sum = (long) runs[i].invokeExact(mode);
                        long elapsed = STATS.getCurrentThreadCpuTime() - cpu;
                        long allocated = STATS.getCurrentThreadAllocatedBytes() - at;
                        if (sum != expected) throw new AssertionError(Long.toHexString(sum));
                        if (pair >= 0) System.out.printf("pair %b %b %d %d %d %d %d%n",
                                frontier, compact, mode, pair, i, elapsed, allocated);
                    }
                }
            }
        }
    }
}
