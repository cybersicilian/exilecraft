package com.cybersicilian.exile_wilderness.client.migrants;

import java.nio.FloatBuffer;

/** One frame of formation poses, retained only as reusable primitive scratch. */
final class BirdBatch {
    private final float[] data = new float[BirdShape.CAPACITY * 7];
    private int used;

    void clear() { used = 0; }
    int count() { return used / 7; }
    float get(int bird, int component) { return data[bird * 7 + component]; }
    int bytes() { return used * Float.BYTES; }
    void write(FloatBuffer buffer) { buffer.put(data, 0, used); }

    void add(float x, float y, float z, float fx, float fz, float beat, int alpha) {
        data[used++] = x;
        data[used++] = y;
        data[used++] = z;
        data[used++] = fx;
        data[used++] = fz;
        data[used++] = beat;
        data[used++] = alpha / 255f;
    }
}
