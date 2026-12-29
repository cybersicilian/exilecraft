package com.cybersicilian.exile_wilderness.world.places;

import java.util.Arrays;
import java.util.function.BiConsumer;

/** Ordered serverbound parts of a single new view. The previous view stays on the host. */
public final class PhotoUpload {
    static final int PART = 30_000;
    private int received;
    private byte[] bytes;

    public static void send(byte[] png, BiConsumer<Integer, byte[]> send) {
        for (int i = 0; i < png.length; i += PART)
            send.accept(i, Arrays.copyOfRange(png, i, Math.min(i + PART, png.length)));
    }

    boolean add(int offset, int total, byte[] data) {
        if (offset != received || total < 1 || total > PlaceView.MAX_BYTES || data.length < 1
                || data.length != Math.min(PART, total - received)) return false;
        if (bytes == null) bytes = new byte[total];
        if (bytes.length != total) return false;
        System.arraycopy(data, 0, bytes, received, data.length);
        received += data.length;
        return true;
    }

    byte[] complete() { return bytes != null && bytes.length == received ? bytes : null; }
}
