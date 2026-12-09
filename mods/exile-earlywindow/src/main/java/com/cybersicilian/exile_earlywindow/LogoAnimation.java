package com.cybersicilian.exile_earlywindow;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.system.MemoryUtil;

/**
 * The title logo going through the tech ladder (stone, brass, copper, steel), the same animation as the title screen's,
 * read from {@code logo.txt}, which pack/tools/earlywindow-art.py writes beside the frame atlas.
 *
 * <p>Time is wall-clock, not the window's frame count, so the loop keeps its pace when the window draws slowly.
 */
final class LogoAnimation {
    /** The colours a bar takes while the logo is in an era: fill, its lit top row, and the leading-edge glow (0xRRGGBB). */
    record Era(String name, int fill, int light, int glow) {}

    record Frame(int millis, int era) {}

    final int frameWidth;
    final int frameHeight;
    final int columns;
    final List<Era> eras;
    final List<Frame> frames;
    private final int loopMillis;
    private final long startNanos = System.nanoTime();

    LogoAnimation(int frameWidth, int frameHeight, int columns, List<Era> eras, List<Frame> frames) {
        if (frames.isEmpty() || eras.isEmpty()) {
            throw new IllegalStateException("logo.txt has no frames or no eras");
        }
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.columns = columns;
        this.eras = List.copyOf(eras);
        this.frames = List.copyOf(frames);
        this.loopMillis = frames.stream().mapToInt(Frame::millis).sum();
    }

    static LogoAnimation read(String resource) {
        var buf = Texture.read(resource);
        byte[] bytes = new byte[buf.remaining()];
        buf.get(bytes);
        MemoryUtil.memFree(buf);
        return parse(new String(bytes, StandardCharsets.UTF_8));
    }

    static LogoAnimation parse(String text) {
        int width = 0;
        int height = 0;
        int columns = 1;
        List<Era> eras = new ArrayList<>();
        List<Frame> frames = new ArrayList<>();
        for (String line : text.split("\n")) {
            String[] p = line.trim().split("\\s+");
            switch (p[0]) {
                case "frame" -> {
                    width = Integer.parseInt(p[1]);
                    height = Integer.parseInt(p[2]);
                }
                case "cols" -> columns = Integer.parseInt(p[1]);
                case "era" -> eras.add(new Era(p[1], colour(p[2]), colour(p[3]), colour(p[4])));
                case "f" -> frames.add(new Frame(Integer.parseInt(p[1]), Integer.parseInt(p[2])));
                default -> { } // comments and blank lines
            }
        }
        return new LogoAnimation(width, height, columns, eras, frames);
    }

    private static int colour(String rgb) {
        String[] c = rgb.split(",");
        return Integer.parseInt(c[0]) << 16 | Integer.parseInt(c[1]) << 8 | Integer.parseInt(c[2]);
    }

    /** The frame showing now. */
    int frameNow() {
        long t = (System.nanoTime() - startNanos) / 1_000_000L % loopMillis;
        for (int i = 0; i < frames.size(); i++) {
            t -= frames.get(i).millis();
            if (t < 0) {
                return i;
            }
        }
        return frames.size() - 1;
    }

    Era eraOf(int frame) {
        return eras.get(Math.floorMod(frames.get(frame).era(), eras.size()));
    }

    /** The frame's cell in the atlas as u0, v0, u1, v1. */
    float[] cell(int frame, int atlasWidth, int atlasHeight) {
        int x = frame % columns * frameWidth;
        int y = frame / columns * frameHeight;
        return new float[] {
            (float) x / atlasWidth, (float) y / atlasHeight,
            (float) (x + frameWidth) / atlasWidth, (float) (y + frameHeight) / atlasHeight
        };
    }
}
