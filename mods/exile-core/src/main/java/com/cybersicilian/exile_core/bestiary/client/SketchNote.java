package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile_core.bestiary.SketchCue.Subject;

/** Pixel strokes in writing order. The ink and the quill tip follow the same path, independent of frame rate. */
final class SketchNote {
    static final int DURATION_MS = 1500;
    private static final int BEGIN = 120, FINISH = 940;
    private static final int INK = 0x412c25, EDGE = 0x593820, GOLD = 0xdda548;
    // Each pair is a point on the paper. A negative x lifts the pen before the next stroke.
    private static final int[] PAW = {
        5,10, 4,8, 5,7, 6,8, 6,10, 5,10, 5,8, -1,0,
        9,7, 8,6, 8,4, 9,3, 10,4, 10,6, 9,7, 9,4, -1,0,
        14,7, 13,6, 13,4, 14,3, 15,4, 15,6, 14,7, 14,4, -1,0,
        17,10, 17,8, 18,7, 19,8, 18,10, 17,10, 18,8, -1,0,
        10,9, 13,9, 14,10, 9,10, 8,11, 15,11, 16,12, 7,12, 6,13, 17,13, 17,14, 6,14,
        6,15, 10,15, 9,16, 7,16, -1,0, 13,15, 17,15, 16,16, 14,16
    };
    private static final int[] LEAF = {
        6,14, 6,10, 8,7, 12,5, 16,5, 19,3, 18,10, 15,14, 12,15, 8,15, 6,14, -1,0,
        4,17, 10,11, 16,7, -1,0, 9,8, 9,12, 13,12, -1,0, 12,7, 12,10, 15,10
    };
    private static final int[] CRYSTAL = {
        4,8, 8,4, 16,4, 20,8, 12,17, 4,8, 20,8, -1,0,
        8,4, 9,8, 12,17, 15,8, 16,4, -1,0, 9,8, 12,4, 15,8
    };

    @FunctionalInterface
    interface Canvas { void fill(int left, int top, int right, int bottom, int argb); }

    private SketchNote() {}

    static void draw(Canvas canvas, Subject subject, int ms, int x, int y) {
        if (ms <= 0 || ms >= DURATION_MS) return;
        float visible = Math.min(1f, Math.min(ms / (float) BEGIN, (DURATION_MS - ms) / 220f));
        int top = y + Math.round((1 - visible) * (ms < BEGIN ? 5 : -5));
        int alpha = Math.round(255 * visible) << 24;
        Canvas page = (l, t, r, b, rgb) -> canvas.fill(x + l, top + t, x + r, top + b, alpha | rgb);
        page.fill(0, 1, 24, 22, EDGE);
        page.fill(1, 0, 23, 23, EDGE);
        page.fill(1, 1, 23, 22, 0xb77d40);
        page.fill(1, 1, 23, 20, 0xe6bf7e);
        page.fill(2, 2, 22, 19, 0xf3dbaa);
        page.fill(2, 1, 22, 2, 0xffebc1);
        page.fill(2, 20, 22, 21, EDGE);
        page.fill(3, 21, 21, 22, 0xe6bf7e);
        page.fill(2, 5, 3, 7, 0xc88a4c);
        page.fill(21, 14, 22, 17, 0xc88a4c);
        if (ms < BEGIN) return;
        int[] path = switch (subject) {
            case CREATURE -> PAW;
            case PLANT -> LEAF;
            case MINERAL -> CRYSTAL;
        };
        int steps = 0;
        for (int i = 2; i < path.length; i += 2) steps += length(path, i);
        int left = steps * (ms - BEGIN) / (FINISH - BEGIN);
        int px = path[0], py = path[1];
        page.fill(px, py, px + 1, py + 1, INK);
        for (int i = 2; i < path.length && left > 0; i += 2) {
            if (path[i] < 0) continue;
            int count = length(path, i);
            int ax = px, ay = py;
            for (int j = 1; j <= count && left > 0; j++, left--) {
                px = ax + Math.round((path[i] - ax) * j / (float) count);
                py = ay + Math.round((path[i + 1] - ay) * j / (float) count);
                page.fill(px, py, px + 1, py + 1, INK);
            }
        }
        if (ms < FINISH + 120) {
            int lift = Math.max(0, ms - FINISH) / 18;
            quill(page, px + lift, py - lift);
        }
    }

    private static int length(int[] p, int i) {
        if (p[i] < 0) return 0;
        if (p[i - 2] < 0) return 1;
        return Math.max(Math.abs(p[i] - p[i - 2]), Math.abs(p[i + 1] - p[i - 1]));
    }

    private static void quill(Canvas g, int x, int y) {
        for (int k = 0; k < 14; k++) {
            int w = k < 4 || k == 13 ? 1 : k < 6 || k > 11 ? 2 : 4;
            g.fill(x + k - w, y - k, x + k + w + 1, y - k + 1, 0x302324);
            int edge = k == 8 || k == 11 ? 1 : w;
            g.fill(x + k - w + 1, y - k, x + k + edge, y - k + 1, k < 4 ? GOLD : 0x669298);
            if (k > 4 && k < 13) g.fill(x + k - w + 1, y - k, x + k, y - k + 1, 0xb8ded3);
            if (k > 2) g.fill(x + k, y - k, x + k + 1, y - k + 1, 0xffebc1);
        }
    }
}
