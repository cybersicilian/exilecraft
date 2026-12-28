package com.crist.celestech.cliente.comun;

import com.crist.celestech.cliente.comun.MallasMaquina.Lectura;
import com.crist.celestech.cliente.comun.MallasMaquina.Pieza;
import com.cybersicilian.exile_core.client.perf.PackedMeshes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipFile;

/** Offline only. Use actual CelesTech records and keep the parsed catalogue reachable throughout. */
public final class CheckMachineUsage {
    private static final String EXPECTED = "1c0d97b3bf80985d5b30308f4d47c4d15739fd03458d0a22eff07a1471a2473a";
    private static final List<Lectura> CATALOG = new ArrayList<>();
    private static final double MIB = 1048576.;
    private static volatile long sink;

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static void load(String file) throws Exception {
        try (var jar = new ZipFile(file)) {
            var names = jar.stream().map(e -> e.getName()).filter(s ->
                    s.startsWith("assets/celestech/mallas/") && s.endsWith(".json")).sorted().toList();
            for (String name : names) {
                try (var reader = new BufferedReader(new InputStreamReader(
                        jar.getInputStream(jar.getEntry(name)), StandardCharsets.UTF_8))) {
                    CATALOG.add(MallasMaquina.leerEnFlujo("celestech", reader));
                }
            }
        }
        assert CATALOG.size() == 53;
    }

    private static void verify() throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        int bones = 0, pieces = 0;
        var seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        try (var out = new DataOutputStream(new java.io.BufferedOutputStream(
                new DigestOutputStream(OutputStream.nullOutputStream(), digest)))) {
            for (var asset : CATALOG) {
                var map = asset.huesos();
                out.writeInt(map.size());
                for (var entry : map.entrySet()) {
                    var row = entry.getValue();
                    assert row == map.get(entry.getKey());
                    bones++;
                    out.writeUTF(entry.getKey());
                    out.writeInt(row.length);
                    for (var piece : row) {
                        pieces++;
                        assert seen.add(piece.datos()) && seen.add(piece.normales());
                        out.writeUTF(piece.textura().toString());
                        for (var values : new float[][]{piece.datos(), piece.cajas(), piece.normales()}) {
                            out.writeInt(values.length);
                            for (float f : values) out.writeInt(Float.floatToRawIntBits(f));
                        }
                        out.writeInt(piece.inicio().length);
                        for (int i : piece.inicio()) out.writeInt(i);
                    }
                }
            }
        }
        var hash = HexFormat.of().formatHex(digest.digest());
        assert bones == 1500 && pieces == 2596 && hash.equals(EXPECTED) : hash;
        System.out.println("Verified 53 assets, 1500 bones and 2596 pieces " + hash);
    }

    private static void touch(Lectura asset) {
        long total = 0;
        for (var row : asset.huesos().values()) for (var piece : row)
            total += piece.datos().length + piece.normales().length;
        sink = total;
    }

    private static void open() {
        long[] times = new long[CATALOG.size()];
        for (int i = 0; i < times.length; i++) {
            long start = System.nanoTime();
            touch(CATALOG.get(i));
            times[i] = System.nanoTime() - start;
        }
        Arrays.sort(times);
        System.out.printf("Open p95=%.3f max=%.3f ms%n", times[50] / 1e6, times[52] / 1e6);
    }

    private static void play(int active, boolean enabled, int ticks) {
        long[] times = new long[ticks];
        var order = new ArrayList<>(CATALOG);
        Collections.shuffle(order, new Random(3709));
        var rows = new ArrayList<Pieza[]>();
        for (var asset : order) rows.addAll(asset.huesos().values());
        long total = 0, work = 0;
        var jobs = new ArrayDeque<Runnable>();
        java.util.concurrent.Executor worker = jobs::add;
        for (int i = 0; i < times.length; i++) {
            for (int j = 0; j < active; j++) touch(order.get(j));
            long start = System.nanoTime();
            if (enabled) PackedMeshes.tick(worker);
            times[i] = System.nanoTime() - start;
            total += times[i];
            assert jobs.size() <= 1;
            start = System.nanoTime();
            if (!jobs.isEmpty()) jobs.remove().run();
            work += System.nanoTime() - start;
        }
        int index = 0;
        for (var asset : order) for (var row : asset.huesos().values()) assert rows.get(index++) == row;
        Arrays.sort(times);
        System.out.printf("Ticks total=%.2f p99=%.3f max=%.3f ms, worker total %.2f ms%n",
                total / 1e6, times[(ticks * 99 - 1) / 100] / 1e6, times[ticks - 1] / 1e6, work / 1e6);
    }

    private static String vertices(boolean upload) throws Exception {
        var method = Arrays.stream(MallasGpu.class.getDeclaredMethods())
                .filter(m -> m.getName().contains("exile$upload")).findFirst().orElseThrow();
        method.setAccessible(true);
        Object other = new Object();
        float[] raw = {42};
        Operation<float[]> original = args -> args[0] == other ? raw : ((Pieza) args[0]).datos();
        assert method.invoke(null, other, original) == raw;
        var digest = MessageDigest.getInstance("SHA-256");
        try (var out = new DataOutputStream(new java.io.BufferedOutputStream(
                new DigestOutputStream(OutputStream.nullOutputStream(), digest)))) {
            for (var asset : CATALOG) for (var row : asset.huesos().values()) for (var piece : row) {
                var values = upload ? (float[]) method.invoke(null, piece, original) : piece.datos();
                if (upload) assert values == method.invoke(null, piece, original);
                out.writeInt(values.length);
                for (float f : values) out.writeInt(Float.floatToRawIntBits(f));
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void uploads(String file) throws Exception {
        String expected = vertices(false);
        assert expected.equals(vertices(true));
        System.out.println("Upload vertices " + expected);
        long baselineCold = 0, baselineWarm = 0;
        for (boolean upload : List.of(false, true)) {
            CATALOG.clear();
            used();
            play(0, true, 100); // drain unreachable weak entries
            long start = used();
            load(file);
            long packed = used();
            assert expected.equals(vertices(upload));
            long cold = used();
            verify(); // CPU draws resume
            long full = used();
            assert expected.equals(vertices(upload));
            play(13, true, 240);
            long warm = used();
            verify();
            play(0, true, 1200);
            long idle = used();
            verify();
            System.out.printf("MiB upload=%s packed=%.2f vertices=%.2f all=%.2f quarter240=%.2f idle=%.2f%n",
                    upload, (packed-start)/MIB, (cold-start)/MIB, (full-start)/MIB, (warm-start)/MIB, (idle-start)/MIB);
            assert Math.abs(idle - packed) < 2 * MIB;
            if (!upload) {
                baselineCold = cold - packed;
                baselineWarm = warm - full;
            } else {
                assert Math.abs(cold - packed) < 2 * MIB;
                assert baselineCold - (cold - packed) > 20 * MIB;
                assert baselineWarm - (warm - full) > 10 * MIB;
            }
        }
    }

    /** Compare the same catalogue on each side of the codec change, including GC
     * between accesses. Allocation and CPU use the calling thread only. */
    private static void codec(String label) throws Exception {
        var stats = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        if (!stats.isThreadAllocatedMemoryEnabled() || !stats.isCurrentThreadCpuTimeSupported()
                || !stats.isThreadCpuTimeEnabled()) throw new IllegalStateException("Need allocation and CPU counters");
        long full = used();
        play(0, true, 1200);
        long idle = used();
        assert idle < full - 40 * MIB;
        for (int pass = -2; pass < 5; pass++) {
            long allocated = stats.getCurrentThreadAllocatedBytes();
            long cpu = stats.getCurrentThreadCpuTime();
            open();
            long openNs = stats.getCurrentThreadCpuTime() - cpu;
            long openBytes = stats.getCurrentThreadAllocatedBytes() - allocated;
            verify();
            assert Math.abs(used() - full) < 2 * MIB;
            allocated = stats.getCurrentThreadAllocatedBytes();
            cpu = stats.getCurrentThreadCpuTime();
            play(0, true, 1200);
            long coolNs = stats.getCurrentThreadCpuTime() - cpu;
            long coolBytes = stats.getCurrentThreadAllocatedBytes() - allocated;
            long now = used();
            assert Math.abs(now - idle) < 2 * MIB;
            System.out.printf(Locale.ROOT, "%s pass=%d openMiB=%.3f openCpuMs=%.3f coolMiB=%.3f coolCpuMs=%.3f freedMiB=%.3f%n",
                    label, pass, openBytes / MIB, openNs / 1e6, coolBytes / MIB, coolNs / 1e6, (full - now) / MIB);
        }
        verify();
    }

    public static void main(String[] args) throws Exception {
        if (!CheckMachineUsage.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        boolean enabled = args[1].equals("new");
        // Warm the parser and codecs. Do not charge lazy class loading to the data.
        load(args[0]);
        verify();
        if (args[1].startsWith("codec-")) {
            codec(args[1]);
            return;
        }
        if (args[1].equals("uploads")) {
            uploads(args[0]);
            return;
        }
        CATALOG.clear();
        long start = used();
        load(args[0]);
        long cold = used();
        open();
        verify();
        long full = used();
        play(13, enabled, 1200);
        long partial = used();
        open();
        verify();
        play(0, enabled, 1200);
        long idle = used();
        open();
        verify();
        System.out.printf("MiB %s cold=%.2f all=%.2f quarter=%.2f idle=%.2f reopen=%.2f%n",
                args[1], (cold-start)/MIB, (full-start)/MIB, (partial-start)/MIB, (idle-start)/MIB, (used()-start)/MIB);
        if (enabled) {
            assert idle < partial && partial < full - 20 * MIB;
            assert Math.abs(idle - cold) < 2 * MIB;
        }
    }
}
