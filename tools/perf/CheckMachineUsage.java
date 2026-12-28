package com.crist.celestech.cliente.comun;

import com.crist.celestech.cliente.comun.MallasMaquina.Lectura;
import com.crist.celestech.cliente.comun.MallasMaquina.Pieza;
import com.cybersicilian.exile_core.client.perf.PackedMeshes;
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

    private static void play(int active, boolean enabled) {
        long[] times = new long[1200];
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
                total / 1e6, times[1187] / 1e6, times[1199] / 1e6, work / 1e6);
    }

    public static void main(String[] args) throws Exception {
        if (!CheckMachineUsage.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        boolean enabled = args[1].equals("new");
        // Warm the parser and codecs. Do not charge lazy class loading to the data.
        load(args[0]);
        verify();
        CATALOG.clear();
        long start = used();
        load(args[0]);
        long cold = used();
        open();
        verify();
        long full = used();
        play(13, enabled);
        long partial = used();
        open();
        verify();
        play(0, enabled);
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
