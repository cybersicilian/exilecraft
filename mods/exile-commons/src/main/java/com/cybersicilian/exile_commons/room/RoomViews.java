package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.JudgeService.View;
import com.cybersicilian.exile.rules.RoomSummary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Pictures of a room for the judge (Ian, 28 Nov 2026: "take screenshots of the room and factor that into the Jev
 * analysis"). A dedicated server can't render, so the pictures come from a player's client standing in the room
 * (world/RoomViewNetwork). They are only asked for on a close call that is already going to the judge, so they
 * cost nothing extra against the daily cap. Pictures are client-made and so untrusted: they are size-checked here,
 * and the judge may only pick among the types the block data already supports ({@link RoomJudge}).
 */
public final class RoomViews {
    public static final int MAX_VIEWS = 3;
    public static final int MAX_VIEW_BYTES = 256 * 1024;
    /** Client-to-server payloads are capped near 32 KiB, so a view travels in parts. */
    public static final int PART_BYTES = 30_000;
    public static final int MAX_PARTS = (MAX_VIEW_BYTES + PART_BYTES - 1) / PART_BYTES;
    /** Longest the judge call waits for pictures before going ahead without them. */
    public static final long WAIT_MS = 10_000;
    /** Render size the client downscales to. Jev refuses pictures near 448x252 and under ("Invalid image dimensions"). */
    public static final int WIDTH = 512;
    public static final int HEIGHT = 288;

    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    private RoomViews() {
    }

    /** Where pictures come from. Completes with what it got (possibly nothing); never fails. */
    @FunctionalInterface
    public interface Source {
        CompletableFuture<List<View>> views(RoomSummary room, Place where);

        Source NONE = (room, where) -> CompletableFuture.completedFuture(List.of());
    }

    /** Where a room is: its dimension and inclusive block bounds. */
    public record Place(String dimension, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public boolean contains(double x, double y, double z) {
            return x >= minX && x < maxX + 1 && y >= minY && y < maxY + 1 && z >= minZ && z < maxZ + 1;
        }
    }

    /** True for a PNG within the size cap. */
    public static boolean acceptable(byte[] png) {
        return png != null && png.length > PNG_MAGIC.length && png.length <= MAX_VIEW_BYTES
                && Arrays.equals(Arrays.copyOf(png, PNG_MAGIC.length), PNG_MAGIC);
    }

    /** Keeps the first {@link #MAX_VIEWS} acceptable pictures, labelled for the judge. */
    public static List<View> clean(List<byte[]> pngs) {
        List<byte[]> ok = new ArrayList<>();
        for (byte[] p : pngs) {
            if (ok.size() < MAX_VIEWS && acceptable(p)) {
                ok.add(p);
            }
        }
        List<View> views = new ArrayList<>();
        for (int i = 0; i < ok.size(); i++) {
            views.add(new View("view " + (i + 1) + " of " + ok.size() + ", from inside the room", ok.get(i)));
        }
        return List.copyOf(views);
    }

    /** Splits a picture into payload-sized parts. */
    public static List<byte[]> split(byte[] png) {
        List<byte[]> parts = new ArrayList<>();
        for (int off = 0; off < png.length; off += PART_BYTES) {
            parts.add(Arrays.copyOfRange(png, off, Math.min(png.length, off + PART_BYTES)));
        }
        return parts;
    }

    /**
     * Rebuilds the pictures of one request from parts, refusing anything out of bounds. Not thread-safe; the server
     * feeds it on the main thread.
     */
    public static final class Assembler {
        private final byte[][][] parts = new byte[MAX_VIEWS][][];
        private final int[] received = new int[MAX_VIEWS];
        private int bytes;
        private boolean broken;

        /** @return false if the part was refused (and the whole request is then dropped) */
        public boolean add(int view, int part, int partCount, byte[] data) {
            if (broken || view < 0 || view >= MAX_VIEWS || partCount < 1 || partCount > MAX_PARTS
                    || part < 0 || part >= partCount || data == null || data.length == 0 || data.length > PART_BYTES) {
                broken = true;
                return false;
            }
            if (parts[view] == null) {
                parts[view] = new byte[partCount][];
            } else if (parts[view].length != partCount) {
                broken = true;
                return false;
            }
            if (parts[view][part] != null) {
                return true; // duplicate; ignore
            }
            bytes += data.length;
            if (bytes > MAX_VIEWS * MAX_VIEW_BYTES) {
                broken = true;
                return false;
            }
            parts[view][part] = data.clone();
            received[view]++;
            return true;
        }

        /** The complete, acceptable pictures so far. */
        public List<View> views() {
            if (broken) {
                return List.of();
            }
            List<byte[]> done = new ArrayList<>();
            for (int v = 0; v < MAX_VIEWS; v++) {
                if (parts[v] == null || received[v] != parts[v].length) {
                    continue;
                }
                int len = 0;
                for (byte[] p : parts[v]) {
                    len += p.length;
                }
                byte[] png = new byte[len];
                int off = 0;
                for (byte[] p : parts[v]) {
                    System.arraycopy(p, 0, png, off, p.length);
                    off += p.length;
                }
                done.add(png);
            }
            return clean(done);
        }
    }
}
