package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.PerfTier;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.*;

/** Real native pixels and packed meshes. No display, network, launcher or GL context. */
public class CheckAdaptive {
    public static void main(String[] args) throws Exception {
        var field = CompactPacing.class.getDeclaredField("PRESSURE");
        field.setAccessible(true);
        var p = (CompactPacing.Pressure)field.get(null);
        var low = PerfTier.LOW;
        var values = Map.of("render_distance","6");
        for (boolean auto : new boolean[]{true,false}) for (boolean pin : new boolean[]{true,false}) {
            var state = new PerfState(auto,low,low,"",values,pin ? values.keySet() : Set.of());
            assert PerfClient.managed(state,"render_distance","6") == (auto && !pin);
            assert !PerfClient.managed(state,"render_distance","8");
        }
        var pixels = new ArrayList<NativeImage>();
        try (var cache = new LayerCache(8 * 4096L)) {
            for(int i=0;i<9;i++) pixels.add(cache.get(""+i,k -> Optional.of(new NativeImage(32,32,false))).orElseThrow());
            assert CompactPacing.snapshot(0).split(" ")[8].equals("0");
            p.sample(100,0);
            p.sample(100,0);
            assert CompactPacing.critical() && CompactPacing.lookQueue(16)==2;
            assert CompactPacing.cacheBudget(Long.MAX_VALUE)==Long.MAX_VALUE;
            cache.trimForPressure(0);
            for(int i=0;i<8;i++) {
                try { pixels.get(i).getPixelRGBA(0,0); throw new AssertionError("pixel buffer retained"); }
                catch (IllegalStateException closed) { /* expected */ }
            }
            pixels.getLast().getPixelRGBA(0,0);
            var raw = new float[4096];
            raw[8] = 1.5f;
            var mesh = PackedMeshes.pack(raw,4);
            assert Arrays.equals(mesh.read(),raw);
            for(int i=0;i<101;i++) PackedMeshes.tick(Runnable::run, CompactPacing.meshIdleTicks(), CompactPacing::cooledMesh);
            assert Arrays.equals(mesh.read(),raw);
            assert CompactPacing.uploadBudget(4_000_000,1)==1_500_000;
            String marker = CompactPacing.snapshot(100);
            System.out.println(marker);
            var parts=marker.split(" ");
            assert parts[5].equals("CRITICAL") && Long.parseLong(parts[8])==7*4096;
            assert Long.parseLong(parts[10])>0 && parts[11].equals("1");
            assert CompactPacing.snapshot(100).endsWith(" 0 0 0 0 0 0 -1");
            for (int i=0;i<9;i++) p.sample(4096L<<20,0);
            assert CompactPacing.lookQueue(16)==16 && CompactPacing.cacheBudget(800)==800;
        }
        System.out.println("PASS pressure-only deltas, native release, lossless mesh return, pins and recovery");
    }
}
