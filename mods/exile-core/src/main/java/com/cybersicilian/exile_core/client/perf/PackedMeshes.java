package com.cybersicilian.exile_core.client.perf;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import net.jpountz.lz4.LZ4Factory;

/** Exact storage for read-only float arrays. Keep one representation per live piece. */
public final class PackedMeshes {
    private static final int IDLE_TICKS = 300;
    // After a GPU upload allow two seconds for CPU draws to resume. The
    // ordinary renderer still uses the full idle window after any read.
    private static final int UPLOAD_IDLE_TICKS = 40;
    private static final int VISITS = 64;
    private static final int FLOATS_PER_TICK = 65536;
    private record Block(byte[] bytes, int rawSize) {
        private static final LZ4Factory CODEC = LZ4Factory.safeInstance();
    }

    private static final ArrayDeque<WeakReference<PackedMeshes>> ACTIVE = new ArrayDeque<>();
    private static volatile int tick;
    private static volatile boolean pending;

    private final int length;
    private final int stride;
    private Block block;
    private WeakReference<float[]> previous;
    private volatile float[] live;
    // Publish tick and last reader together. Bit zero denotes an upload.
    private volatile long lastUse;

    public interface Source {
        float[] exile$verticesForUpload();
    }

    private PackedMeshes(int length, int stride, Block block) {
        this.length = length;
        this.stride = stride;
        this.block = block;
    }

    public static PackedMeshes pack(float[] values, int stride) {
        if (values == null || values.length < 256 || values.length > 300000
                || stride < 1 || stride > 16 || values.length % stride != 0) return null;
        Block block = encode(values, stride);
        if (block == null || block.bytes.length + 128 >= values.length * Float.BYTES) return null;
        return new PackedMeshes(values.length, stride, block);
    }

    // A single reclaimable workspace. Concurrent users get independent arrays,
    // and the pool never points at a live model or a published block.
    private static final class Scratch {
        static final AtomicReference<WeakReference<Scratch>> available = new AtomicReference<>();
        final WeakReference<Scratch> ref = new WeakReference<>(this);
        ByteBuffer raw;
        float[] palette;
        char[] codes;
        byte[] compressed;
        Int2IntOpenHashMap ids;

        static Scratch take(int bytes) {
            var ref = available.getAndSet(null);
            var scratch = ref == null ? null : ref.get();
            if (scratch == null) scratch = new Scratch();
            if (scratch.raw == null || scratch.raw.capacity() < bytes)
                scratch.raw = ByteBuffer.allocate(bytes);
            scratch.raw.clear().limit(bytes);
            return scratch;
        }

        void release() {
            available.compareAndSet(null, ref);
        }
    }

    // Keep palette insertion order, including signed zero and raw NaN payloads.
    // Cache each ID once, then transpose the codes so each attribute is contiguous.
    private static Block encode(float[] values, int stride) {
        var scratch = Scratch.take(values.length * Float.BYTES);
        try {
            var raw = scratch.raw;
            var ids = scratch.ids;
            // Avoid clearing an oversized table for every later small piece.
            if (ids == null || (ids.size() > 4096 && values.length < ids.size())) {
                scratch.ids = ids = new Int2IntOpenHashMap(256);
                ids.defaultReturnValue(-1);
            } else ids.clear();
            if (scratch.codes == null || scratch.codes.length < values.length)
                scratch.codes = new char[values.length];
            char[] codes = scratch.codes;
            raw.putInt(0);
            for (int i = 0; i < values.length; i++) {
                int bits = Float.floatToRawIntBits(values[i]);
                int next = ids.size();
                int id = ids.putIfAbsent(bits, next);
                if (id == -1) {
                    if (next >= 65536 || raw.remaining() < Integer.BYTES) return null;
                    raw.putInt(bits);
                    id = next;
                }
                codes[i] = (char) id;
            }
            raw.putInt(0, ids.size());
            boolean narrow = ids.size() <= 256;
            if (raw.remaining() < values.length * (narrow ? 1 : 2)) return null;
            for (int column = 0; column < stride; column++) {
                if (narrow) {
                    for (int i = column; i < values.length; i += stride) raw.put((byte) codes[i]);
                } else {
                    for (int i = column; i < values.length; i += stride) raw.putChar(codes[i]);
                }
            }
            var codec = Block.CODEC.fastCompressor();
            int size = codec.maxCompressedLength(raw.position());
            if (scratch.compressed == null || scratch.compressed.length < size)
                scratch.compressed = new byte[size];
            int written = codec.compress(raw.array(), 0, raw.position(), scratch.compressed, 0, size);
            return new Block(Arrays.copyOf(scratch.compressed, written), raw.position());
        } finally {
            scratch.release();
        }
    }

    private float[] decode() {
        var scratch = Scratch.take(block.rawSize);
        try {
            var raw = scratch.raw;
            Block.CODEC.fastDecompressor().decompress(block.bytes, 0, raw.array(), 0, block.rawSize);
            int count = raw.getInt();
            if (scratch.palette == null || scratch.palette.length < count)
                scratch.palette = new float[count];
            float[] palette = scratch.palette;
            for (int i = 0; i < count; i++) palette[i] = Float.intBitsToFloat(raw.getInt());
            var values = new float[length];
            for (int column = 0; column < stride; column++) {
                if (count <= 256) {
                    for (int i = column; i < length; i += stride)
                        values[i] = palette[Byte.toUnsignedInt(raw.get())];
                } else {
                    for (int i = column; i < length; i += stride)
                        values[i] = palette[raw.getChar()];
                }
            }
            return values;
        } finally {
            scratch.release();
        }
    }

    public float[] read() {
        long now = (long) tick << 1;
        if (lastUse != now) lastUse = now;
        var current = live;
        return current != null ? current : open();
    }

    /** The upload writer never stores the array. A one-off upload can leave the
     * compressed form in place, while a CPU read can still adopt the same array. */
    public synchronized float[] upload() {
        int now = tick;
        long use = lastUse;
        lastUse = ((long) now << 1) | 1L;
        if (live != null) return live;
        var values = previous == null ? null : previous.get();
        if (values != null) return values;
        // If GC keeps reclaiming the data between nearby uploads, promote
        // on the second decode. This prevents a decode per frame under pressure.
        if (previous != null && (use & 1L) != 0 && !idleAt(use, now, IDLE_TICKS)) return open();
        values = decode();
        previous = new WeakReference<>(values);
        return values;
    }

    private static boolean idleAt(long use, int now, int idle) {
        int delay = (use & 1L) == 0 ? idle : Math.min(idle, UPLOAD_IDLE_TICKS);
        return now - (int) (use >> 1) >= delay;
    }

    private synchronized float[] open() {
        if (live != null) return live;
        var values = previous == null ? null : previous.get();
        if (values == null) values = decode();
        block = null;
        previous = null;
        live = values;
        synchronized (ACTIVE) {
            ACTIVE.addLast(new WeakReference<>(this));
        }
        return values;
    }

    private boolean cool(int now, int idle, java.util.function.LongConsumer cooled) {
        if (!idleAt(lastUse, now, idle)) return false;
        // No lock during compression. The renderer can still read these immutable floats.
        Block packed = encode(live, stride);
        synchronized (this) {
            long use = lastUse;
            if (!idleAt(use, now, idle)) return false;
            if (packed == null || packed.bytes.length + 128 >= length * Float.BYTES) return true;
            block = packed;
            previous = new WeakReference<>(live);
            live = null;
            // Count only savings attributable to the adaptive pressure policy.
            if (!idleAt(use, now, IDLE_TICKS)) cooled.accept((long) length * Float.BYTES - packed.bytes.length);
            return true;
        }
    }

    /** One caller on the client thread. Never queue behind another pending sweep. */
    public static void tick(Executor worker) {
        tick(worker, IDLE_TICKS, ignored -> {});
    }

    static void tick(Executor worker, int idle, java.util.function.LongConsumer cooled) {
        int now = ++tick;
        if (pending) return;
        synchronized (ACTIVE) {
            int count = Math.min(VISITS, ACTIVE.size());
            for (int i = 0; i < count; i++) {
                var ref = ACTIVE.getFirst();
                var mesh = ref.get();
                if (mesh != null && idleAt(mesh.lastUse, now, idle)) {
                    pending = true;
                    break;
                }
                ACTIVE.removeFirst();
                if (mesh != null) ACTIVE.addLast(ref);
            }
        }
        if (!pending) return;
        try {
            worker.execute(() -> sweep(idle, cooled));
        } catch (RejectedExecutionException stopping) {
            pending = false;
        }
    }

    private static void sweep(int idle, java.util.function.LongConsumer cooled) {
        try {
            int now = tick;
            int budget = FLOATS_PER_TICK;
            for (int i = 0; i < VISITS && budget > 0; i++) {
                WeakReference<PackedMeshes> ref;
                synchronized (ACTIVE) {
                    ref = ACTIVE.pollFirst();
                }
                if (ref == null) break;
                var mesh = ref.get();
                if (mesh == null) continue;
                if (mesh.cool(now, idle, cooled)) budget -= mesh.length;
                else {
                    synchronized (ACTIVE) {
                        ACTIVE.addLast(ref);
                    }
                }
            }
        } finally {
            pending = false;
        }
    }
}
