package com.cybersicilian.exile_core.client.perf;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;

public final class CheckMenuHeap {
    private static volatile byte[][] live, scratch;
    private static final int MIB = 1 << 20;

    private static byte[][] fill(int size) {
        var a = new byte[size * 4][];
        for (int i = 0; i < a.length; i++) {
            a[i] = new byte[MIB / 4 - 16];
            Arrays.fill(a[i], (byte)i);
        }
        return a;
    }

    private static List<String> settings() {
        var vm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        return List.of("MinHeapFreeRatio","MaxHeapFreeRatio","G1PeriodicGCInterval").stream()
                .map(k -> vm.getVMOption(k).getValue()).toList();
    }

    private static final class Disposable extends ClassLoader {
        void load(byte[] data) { defineClass(null, data, 0, data.length); }
    }

    private static void loadTemporaryClasses() throws Exception {
        try (var in = CheckMenuHeap.class.getResourceAsStream("CheckMenuHeap.class")) {
            byte[] data = in.readAllBytes();
            for (int i = 0; i < 384; i++) new Disposable().load(data);
        }
    }

    private static void sample(String name) throws Exception {
        if (Boolean.getBoolean("sample")) {
            System.out.println("read " + name);
            if (System.in.read() < 0) throw new IllegalStateException("No observer");
        }
    }

    public static void main(String[] args) throws Exception {
        var gate = new MenuHeap.Window();
        long t = 10_000_000_000L;
        assert !gate.ready(false,true,t);
        assert !gate.ready(false,false,t+1);
        assert !gate.ready(false,true,2*t);
        assert gate.ready(false,true,3*t);
        assert !gate.ready(false,true,4*t);
        assert !gate.ready(true,true,5*t);
        assert !gate.ready(false,true,6*t);
        assert gate.ready(false,true,7*t);
        var baseline = settings();
        MenuHeap.idle(() -> false);
        assert settings().equals(baseline);
        if (args[0].equals("cancel")) {
            for (int attempt=0; attempt<2; attempt++) {
                var visits = new java.util.concurrent.atomic.AtomicInteger();
                MenuHeap.idle(() -> {
                    if (visits.incrementAndGet()==1) return true;
                    assert settings().equals(List.of("3","6","2000"));
                    return false;
                });
                assert visits.get()==2 && settings().equals(baseline);
            }
            System.out.println("Cancelled twice and restored " + baseline);
            return;
        }
        if (args[0].equals("skip")) {
            MenuHeap.idle(() -> true);
            assert settings().equals(baseline);
            System.out.println("preserved " + baseline);
            return;
        }
        var rt = Runtime.getRuntime();
        var limit = rt.maxMemory();
        if (Boolean.getBoolean("sample")) System.out.println("PID " + ProcessHandle.current().pid());
        var classes = ManagementFactory.getClassLoadingMXBean();
        int size = Integer.parseInt(args[1]);
        int peak = args.length > 2 ? Integer.parseInt(args[2]) : 940;
        int refill = args.length > 3 ? Integer.parseInt(args[3]) : 895;
        live = fill(size);
        scratch = fill(peak-size);
        loadTemporaryClasses();
        long unloaded = classes.getUnloadedClassCount();
        long before = rt.totalMemory();
        scratch = null;
        sample("load");
        Thread.sleep(4300);
        if (args[0].equals("on")) MenuHeap.idle(() -> true);
        else Thread.sleep(6500);
        Thread.sleep(500);
        assert settings().equals(baseline);
        long after = rt.totalMemory();
        sample("idle");
        System.out.println("unloaded " + (classes.getUnloadedClassCount() - unloaded));
        long start = System.nanoTime();
        scratch = fill(refill-size);
        long elapsed = System.nanoTime()-start;
        for (int i = 0; i < live.length; i++) assert live[i][107] == (byte)i;
        assert rt.maxMemory() == limit;
        sample("refill");
        System.out.printf("%s live=%d before=%d after=%d refill=%d refillMs=%.1f %s%n",
                args[0], size, before/MIB, after/MIB, rt.totalMemory()/MIB, elapsed/1e6, settings());
    }
}
