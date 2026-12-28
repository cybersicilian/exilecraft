package com.cybersicilian.exile.compat.plan;

import java.io.ByteArrayOutputStream;

/** MineTorio packed Places. Sorted offsets are x + width * (z + depth * y).
 * Positive deltas and zero-based palette indices use unsigned VarInts. Air costs no space. */
final class Places {
    private Places() {}

    static final class Writer {
        private final ByteArrayOutputStream data = new ByteArrayOutputStream();
        private int last = -1;
        int count;

        void add(int at, int palette) {
            if (at <= last || palette < 0) throw new IllegalArgumentException("unordered placement");
            write(at - last);
            write(palette);
            last = at;
            count++;
        }

        private void write(int n) {
            while (n >= 128) {
                data.write(128 | (n & 127));
                n >>>= 7;
            }
            data.write(n);
        }

        byte[] bytes() { return data.toByteArray(); }
    }

    static final class Cursor {
        private final byte[] data;
        private int next;
        int at = -1, key;

        Cursor(byte[] data) { this.data = data; }

        boolean more() { return next < data.length; }

        void advance(int volume, int colors) {
            int delta = read();
            key = read();
            if (delta == 0 || delta >= volume - at || key >= colors)
                throw new IllegalArgumentException("invalid placement");
            at += delta;
        }

        private int read() {
            int n = 0;
            for (int shift = 0; shift <= 21 && more(); shift += 7) {
                int b = data[next++] & 255;
                n |= (b & 127) << shift;
                if (b < 128) return n;
            }
            throw new IllegalArgumentException("invalid VarInt");
        }
    }
}
