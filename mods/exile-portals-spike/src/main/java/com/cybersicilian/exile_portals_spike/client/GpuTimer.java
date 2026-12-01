package com.cybersicilian.exile_portals_spike.client;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/** GPU time of the window pass, from GL_TIME_ELAPSED queries read a few frames late (never stalls the pipeline). */
final class GpuTimer {
    private static final int N = 8;
    private static int[] queries;
    private static final boolean[] pending = new boolean[N];
    private static int next;
    private static boolean open;
    /** Summed GPU nanoseconds and samples since the last {@link #take}. */
    static long nanos, samples;

    private GpuTimer() {}

    static void begin() {
        if (queries == null) {
            queries = new int[N];
            GL15.glGenQueries(queries);
        }
        collect();
        if (pending[next]) return; // ring full: skip timing this frame
        GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, queries[next]);
        open = true;
    }

    static void end() {
        if (!open) return;
        GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
        pending[next] = true;
        next = (next + 1) % N;
        open = false;
    }

    private static void collect() {
        for (int i = 0; i < N; i++) {
            if (pending[i] && GL15.glGetQueryObjecti(queries[i], GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
                nanos += GL33.glGetQueryObjecti64(queries[i], GL15.GL_QUERY_RESULT);
                samples++;
                pending[i] = false;
            }
        }
    }

    /** GPU ms per frame since the last call (a frame may hold several timed passes), and resets. */
    static double take(int frames) {
        double ms = frames == 0 ? 0 : nanos / 1e6 / frames;
        nanos = 0;
        samples = 0;
        return ms;
    }
}
