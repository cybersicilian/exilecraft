package com.cybersicilian.exile_core.client.perf;

import com.google.gson.Gson;
import java.io.*;
import java.lang.management.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** A bounded, local, append-only stream. File and OS work stays off the renderer. */
final class PlayRecorder {
    private static final long LIMIT = TimeUnit.MINUTES.toNanos(30);
    private static final Pattern SYMBOL = Pattern.compile("[A-Za-z_$][A-Za-z0-9_.$]{0,179}");
    private final PlayRequest request;
    private final Gson gson = new Gson();
    private final PlayFrames frames;
    private final long start = System.nanoTime();
    private BufferedWriter writer;
    private int remaining = 12 * 1024 * 1024;
    private boolean closed;
    private WindowsMemory windows;
    volatile boolean stopped;
    volatile boolean frameError;

    PlayRecorder(PlayRequest request, PlayFrames frames) {
        this.request = request;
        this.frames = frames;
    }

    void start(boolean compact) {
        Thread.ofPlatform().daemon().name("Exilecraft local report").start(() -> record(compact, LIMIT));
    }

    private BufferedWriter compressed() throws IOException {
        var out = Files.newOutputStream(request.file(), StandardOpenOption.CREATE_NEW);
        try {
            // SYNC_FLUSH keeps each completed sample recoverable even without a final gzip trailer.
            var gzip = new GZIPOutputStream(out,8192,true);
            return new BufferedWriter(new OutputStreamWriter(gzip,StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException failed) {
            out.close();
            throw failed;
        }
    }

    void record(boolean compact, long duration) {
        Thread shutdown = new Thread(() -> finish("shutdown"),"Exilecraft report close");
        try {
            writer = compressed();
            var rt = Runtime.getRuntime();
            String platform = System.getProperty("os.name","").toLowerCase(Locale.ROOT);
            String os = platform.startsWith("windows") ? "windows" : platform.startsWith("mac") ? "mac" : "other";
            line(Map.of("schema",1,"build",request.build(),"options",request.options(),"os",os,
                    "java",Runtime.version().feature(),"processors",rt.availableProcessors(),
                    "compact",compact,"heapLimitBytes",rt.maxMemory(),"startMs",System.currentTimeMillis()));
            writer.flush();
            Runtime.getRuntime().addShutdownHook(shutdown);
            if (os.equals("windows") && System.getProperty("os.arch","").equals("amd64")) {
                try { windows = new WindowsMemory(); }
                catch (RuntimeException | LinkageError unavailable) { /* JVM samples still work. */ }
            }
            do {
                var sample = memory();
                synchronized (this) {
                    if (closed) return;
                    drain();
                    line(sample);
                    writer.flush();
                }
                Thread.sleep(1000);
            } while (!stopped && System.nanoTime() - start < duration && remaining > 65536);
            finish(remaining <= 65536 ? "sizeLimit" : "timeLimit");
        } catch (IOException | RuntimeException | LinkageError | InterruptedException failed) {
            finish("interrupted");
        } finally {
            try { Runtime.getRuntime().removeShutdownHook(shutdown); } catch (RuntimeException ignored) {}
            if (windows != null) windows.close();
        }
    }

    private void drain() throws IOException {
        for (int i=0; i<64; i++) {
            var window = frames.ready.poll();
            if (window == null) break;
            line(window);
        }
    }

    private void line(Object data) throws IOException {
        String json = gson.toJson(data);
        // Fields contain only ASCII identifiers, fixed labels and numeric values.
        if ((remaining -= json.length()+1) < 0) throw new IOException("Report full");
        writer.write(json);
        writer.write('\n');
    }

    private synchronized void finish(String reason) {
        if (closed) return;
        closed = stopped = true;
        if (writer == null) return;
        try (var out = writer) {
            drain();
            line(Map.of("end",reason,"atMs",System.currentTimeMillis(),
                    "dropped",frames.dropped,"frameError",frameError));
        } catch (IOException | RuntimeException ignored) { /* Previous flushes are still readable. */ }
    }

    private Map<String,Object> memory() {
        var m = new LinkedHashMap<String,Object>();
        m.put("atMs",System.currentTimeMillis());
        m.put("uptimeMs",ManagementFactory.getRuntimeMXBean().getUptime());
        var rt = Runtime.getRuntime();
        m.put("heapCommittedBytes",rt.totalMemory());
        m.put("heapUsedBytes",rt.totalMemory()-rt.freeMemory());
        m.put("nonHeapBytes",ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed());
        for (var pool : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class))
            if (pool.getName().equals("direct")) m.put("directBytes",pool.getMemoryUsed());
        long gcMs = 0, gcCount = 0;
        for (var collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcMs += Math.max(0,collector.getCollectionTime());
            gcCount += Math.max(0,collector.getCollectionCount());
        }
        m.put("gcMs",gcMs);
        m.put("gcCount",gcCount);
        try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
                m.put("systemBytes",os.getTotalMemorySize());
                m.put("availableBytes",os.getFreeMemorySize());
                m.put("cpuNs",os.getProcessCpuTime());
            }
        } catch (RuntimeException | LinkageError ignored) {}
        if (windows != null) {
            try { windows.sample(m); }
            catch (RuntimeException | LinkageError unavailable) {
                windows.close();
                windows = null;
            }
        }
        Thread render = frames.renderer;
        if (render != null) {
            long lag = Math.max(0,(System.nanoTime()-frames.last)/1_000_000);
            m.put("frameAgeMs",lag);
            var threads = ManagementFactory.getThreadMXBean();
            if (threads.isThreadCpuTimeSupported() && threads.isThreadCpuTimeEnabled())
                m.put("renderCpuNs",threads.getThreadCpuTime(render.threadId()));
            if (lag >= 250 || (lag < 100 && render.getState()==Thread.State.RUNNABLE)) {
                var trace = new ArrayList<String>();
                for (var frame : render.getStackTrace()) {
                    String name = frame.getClassName()+"."+frame.getMethodName();
                    if (SYMBOL.matcher(name).matches()) trace.add(name+":"+frame.getLineNumber());
                    if (trace.size() == 10) break;
                }
                m.put(lag >= 250 ? "stall" : "renderSample",trace);
            }
        }
        m.put("dropped",frames.dropped);
        m.put("frameError",frameError);
        return m;
    }
}
