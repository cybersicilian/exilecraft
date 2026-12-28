package net.caffeinemc.mods.sodium.client.util;

import java.nio.ByteBuffer;

/** Supply deterministic upload bytes without initializing the client's allocation tracer. */
public final class NativeBuffer {
    private static long total;
    private ByteBuffer data;
    public NativeBuffer(int size) {
        data = ByteBuffer.allocate(size);
        total += size;
    }
    public int getLength() { return data.capacity(); }
    public ByteBuffer getDirectBuffer() { return data.duplicate(); }
    public void free() { total -= getLength(); data = null; }
    public static long getTotalAllocated() { return total; }
}
