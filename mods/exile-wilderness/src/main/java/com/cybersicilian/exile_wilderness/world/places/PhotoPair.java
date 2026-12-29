package com.cybersicilian.exile_wilderness.world.places;

import java.util.Arrays;
import java.util.function.Consumer;

/** One ordered, size-bounded transfer. The transport discards the whole pair on a refused part. */
public final class PhotoPair {
    static final int PART = 30_000;
    private int split, received;
    private byte[] bytes;

    public static void send(byte[] a, byte[] b, Consumer<byte[]> send) {
        for (byte[] image : new byte[][]{a, b}) {
            for (int i = 0; i < image.length; i += PART)
                send.accept(Arrays.copyOfRange(image, i, Math.min(i + PART, image.length)));
        }
    }

    boolean add(int offset, int first, int total, byte[] data) {
        if (offset != received || first < 1 || first > PlaceView.MAX_BYTES || total <= first
                || total > first + PlaceView.MAX_BYTES || data.length < 1 || data.length > PART
                || received + data.length > total) return false;
        if (bytes == null) {
            split = first;
            bytes = new byte[total];
        }
        if (bytes.length != total || first != split) return false;
        System.arraycopy(data, 0, bytes, received, data.length);
        received += data.length;
        return true;
    }

    boolean complete() { return bytes != null && bytes.length == received; }
    byte[] first() { return Arrays.copyOf(bytes, split); }
    byte[] second() { return Arrays.copyOfRange(bytes, split, received); }
}
