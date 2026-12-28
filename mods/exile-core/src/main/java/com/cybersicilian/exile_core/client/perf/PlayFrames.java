package com.cybersicilian.exile_core.client.perf;

import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;

/** One producer (render thread). Keep transitions out of both neighbouring frame distributions. */
final class PlayFrames {
    record View(int visit, String scene, boolean focused, boolean alive, boolean hud, String world) {}
    record Settings(int width, int height, int distance, int simulation, int cap, boolean vsync, String tier,
                    String shaders, int entities, int sections, int pingMs, int mipmaps, int camera, String gpu) {}
    record Window(long endMs, View view, Settings settings, int frames, long elapsedUs, long p50Us,
                  long p95Us, long p99Us, long worstUs, int over50Ms, int over100Ms, int moving) {}

    final ArrayBlockingQueue<Window> ready = new ArrayBlockingQueue<>(64);
    private final long[] samples = new long[2048];
    private int count, moving;
    private long start, previous;
    private View view;
    private Settings settings;
    volatile int dropped;
    volatile long last;
    volatile Thread renderer;

    boolean needsSettings() { return settings == null; }
    void settings(Settings next) { settings = next; }

    void frame(long now, long atMs, int visit, String scene, boolean focused, boolean alive, boolean hud,
               String world, boolean walking) {
        last = now;
        if (renderer == null) renderer = Thread.currentThread();
        if (view == null || visit != view.visit || !scene.equals(view.scene) || focused != view.focused
                || alive != view.alive || hud != view.hud || !world.equals(view.world)) {
            if (count > 0) finish(atMs - (now - previous) / 1_000_000);
            view = new View(visit,scene,focused,alive,hud,world);
            start = previous = now;
            settings = null;
            return;
        }
        samples[count++] = (now - previous) / 1000;
        previous = now;
        if (walking) moving++;
        if (now - start >= 1_000_000_000L || count == samples.length) finish(atMs);
    }

    private void finish(long atMs) {
        Arrays.sort(samples, 0, count);
        int slow = 0, stalls = 0;
        for (int i = 0; i < count; i++) {
            if (samples[i] > 50_000) slow++;
            if (samples[i] > 100_000) stalls++;
        }
        if (!ready.offer(new Window(atMs,view,settings,count,(previous-start)/1000,
                percentile(50),percentile(95),percentile(99),samples[count-1],slow,stalls,moving))) dropped++;
        start = previous;
        count = moving = 0;
        settings = null;
    }

    private long percentile(int pct) { return samples[(count*pct-1)/100]; }
}
