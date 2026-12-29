package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ForwardingList;
import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.RandomAccess;
import java.util.concurrent.atomic.AtomicReference;
import net.jpountz.lz4.LZ4Factory;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Lossless cold storage for a private list of standard, untinted, single-sprite quads. */
public final class PackedQuads extends ForwardingList<BakedQuad> implements RandomAccess {
    private static final int WORDS = 32;
    // Four XYZ/UV records plus one shared normal per face. All words stay bit-exact.
    private static final int STORED = 4 * 5 + 1;
    private static final int STRIDE = STORED * Integer.BYTES + 1;
    private static final Direction[] DIRECTIONS = Direction.values();

    private static final int PAGE = 1536;
    // One normal and four XYZ triples. In split pages the eight UV words and flags follow.
    private static final int BODY = 13 * Integer.BYTES;

    // The interner has weak keys. Its entries never contain models, sprites or
    // mutable quads. Equality checks the full bytes even on a hash collision.
    private record Geometry(byte[] bytes) {
        static final Interner<Geometry> pool = Interners.newWeakInterner();
        @Override public int hashCode() { return Arrays.hashCode(bytes); }
        @Override public boolean equals(Object o) {
            return this == o || o instanceof Geometry g && Arrays.equals(bytes, g.bytes);
        }
    }

    private Geometry geometry;
    // A rectangular page needs just the two opposite UV corners.
    private static final int RECT_WORDS = STORED - 4;
    private final boolean columns;
    private boolean rectangular;
    private PackedQuads[] pages;
    private final TextureAtlasSprite sprite;
    private final int count;
    private byte[] packed;
    private volatile List<BakedQuad> live;

    private PackedQuads(TextureAtlasSprite sprite, int count, byte[] packed, boolean columns, PackedQuads[] pages) {
        this.columns = columns;
        this.pages = pages;
        this.sprite = sprite;
        this.count = count;
        this.packed = packed;
    }

    public static List<BakedQuad> pack(List<BakedQuad> source) {
        boolean columns = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.furnitureColumns", "true"));
        if (source == null || source.getClass() != ArrayList.class || source.size() < 24
                || source.size() > 3 * PAGE) return source;
        if (source.size() > PAGE && !Boolean.parseBoolean(
                System.getProperty("exilecraft.optimize.furniturePages", "true"))) return source;
        var first = source.getFirst();
        if (first == null || first.getClass() != BakedQuad.class || first.getSprite() == null) return source;
        var sprite = first.getSprite();
        int n = source.size();
        if (n <= PAGE) {
            var packed = page(source, sprite, 0, n, columns);
            return packed == null ? source : packed;
        }
        // Balance the pages so the last one is never a single quad. Even a mixed
        // or unsupported last page must return the entire original list untouched.
        var pages = new PackedQuads[Math.ceilDiv(n, PAGE)];
        int width = Math.ceilDiv(n, pages.length);
        for (int i = 0; i < pages.length; i++) {
            int offset = width * i;
            pages[i] = page(source, sprite, offset, Math.min(width, n - offset), columns);
            if (pages[i] == null) return source;
        }
        return new PackedQuads(sprite, n, null, columns, pages);
    }

    // Retain at most one idle pair, reclaimable at the next collection. Each
    // checkout owns its buffers exclusively, including during concurrent bakes.
    private static final class Buffers {
        static final AtomicReference<WeakReference<Buffers>> available = new AtomicReference<>();
        Geometry previous;
        int boundary;
        final byte[] raw;
        final byte[] compressed;

        Buffers(int length) {
            raw = new byte[length];
            compressed = new byte[LZ4Factory.safeInstance().fastCompressor().maxCompressedLength(length)];
        }
    }

    private static PackedQuads page(List<BakedQuad> source, TextureAtlasSprite sprite,
                                    int start, int n, boolean columns) {
        var ref = Buffers.available.getAndSet(null);
        var pair = ref == null ? null : ref.get();
        if (pair == null || pair.raw.length < STRIDE * n) pair = new Buffers(STRIDE * n);
        try {
            return encode(source, sprite, start, n, columns, pair);
        } finally {
            Buffers.available.compareAndSet(null, new WeakReference<>(pair));
        }
    }

    private static PackedQuads encode(List<BakedQuad> source, TextureAtlasSprite sprite,
                                      int start, int n, boolean columns, Buffers pair) {
        int length = STRIDE * n;
        byte[] bytes = pair.raw;
        var data = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder());
        int step = n * Integer.BYTES;
        int positionStep = (columns ? 3 : 5) * step;
        int uvStep = (columns ? 2 : 5) * step;
        int uvStart = (columns ? 13 : 4) * step;
        boolean rectangle = columns;
        for (int i = 0; i < n; i++) {
            var quad = source.get(start + i);
            if (quad == null || quad.getClass() != BakedQuad.class || quad.getSprite() != sprite
                    || quad.getDirection() == null || quad.getTintIndex() != -1 || !quad.hasAmbientOcclusion())
                return null;
            int[] vertices = quad.getVertices();
            if (vertices == null || vertices.length != WORDS) return null;
            // Compare raw words, including NaN payloads and the sign of zero.
            rectangle = rectangle && vertices[4] == vertices[12] && vertices[20] == vertices[28]
                    && vertices[5] == vertices[29] && vertices[13] == vertices[21];
            bytes[STORED * step + i] = (byte) (quad.getDirection().ordinal() | (quad.isShade() ? 8 : 0));
            int offset = i * Integer.BYTES;
            int normal = vertices[7];
            data.putInt(offset, normal);
            int uv = offset + uvStart;
            for (int j = 0; j < WORDS; j += 8, offset += positionStep, uv += uvStep) {
                // Only omit white color, zero light and repeated normals after checking each vertex.
                if (vertices[j + 3] != -1 || vertices[j + 6] != 0 || vertices[j + 7] != normal) return null;
                data.putInt(offset + step, vertices[j]);
                data.putInt(offset + 2 * step, vertices[j + 1]);
                data.putInt(offset + 3 * step, vertices[j + 2]);
                data.putInt(uv, vertices[j + 4]);
                data.putInt(uv + step, vertices[j + 5]);
            }
        }
        var codec = LZ4Factory.safeInstance().fastCompressor();
        byte[] scratch = pair.compressed;
        // Either layout may overwrite the cached raw body, even on a failed pack.
        Geometry body = pair.previous;
        pair.previous = null;
        if (columns) {
            int boundary = BODY * n;
            // The previous body lives in the front of the idle scratch array.
            // Only reuse it on a full byte match, even across reloads and rotations.
            if (body == null || pair.boundary != boundary
                    || !Arrays.equals(bytes, 0, boundary, scratch, 0, boundary)) {
                int size = codec.compress(bytes, 0, boundary, scratch, 0, scratch.length);
                if (size >= length) return null;
                body = Geometry.pool.intern(new Geometry(Arrays.copyOf(scratch, size)));
                System.arraycopy(bytes, 0, scratch, 0, boundary);
                pair.boundary = boundary;
            }
            if (rectangle) {
                // Keep UV pairs 0 and 2 followed by the flags, leaving the shared body alone.
                System.arraycopy(bytes, uvStart + 4 * step, bytes, uvStart + 2 * step, 2 * step);
                System.arraycopy(bytes, STORED * step, bytes, RECT_WORDS * step, n);
                length -= 4 * step;
            }
            // The finish fits after the raw body in the same max-compressed-length buffer.
            int tail = codec.compress(bytes, boundary, length - boundary, scratch, boundary, scratch.length - boundary);
            if (body.bytes.length + tail >= STRIDE * n) return null;
            pair.previous = body;
            var page = new PackedQuads(sprite, n, Arrays.copyOfRange(scratch, boundary, boundary + tail), true, null);
            page.geometry = body;
            page.rectangular = rectangle;
            return page;
        }
        int size = codec.compress(bytes, 0, length, scratch, 0, scratch.length);
        return size < length ? new PackedQuads(sprite, n, Arrays.copyOf(scratch, size), false, null) : null;
    }

    // Indexed access need only thaw one page. A mutable view or iterator opens
    // the complete list, reusing every quad that has already escaped.
    @Override public BakedQuad get(int index) {
        var current = live;
        if (current != null) return current.get(index);
        synchronized (this) {
            if (pages == null) return open().get(index);
            java.util.Objects.checkIndex(index, count);
            int width = pages[0].count;
            var page = pages[index / width];
            var opened = page.live;
            if (opened != null) return opened.get(index % width);
            var result = page.get(index % width);
            // Indexed renderers can traverse the entire list without ever asking
            // for an iterator. Join when the last page opens so subsequent
            // draws use the same lock-free list as a single-page model.
            for (var part : pages) if (part.live == null) return result;
            open();
            return result;
        }
    }

    @Override public int size() {
        var current = live;
        return current == null ? count : current.size();
    }

    @Override public boolean isEmpty() { return size() == 0; }

    @Override protected List<BakedQuad> delegate() {
        var current = live;
        return current == null ? open() : current;
    }

    private synchronized List<BakedQuad> open() {
        if (live != null) return live;
        var result = new ArrayList<BakedQuad>(count);
        if (pages != null) {
            // Child pages never escape this list. Under the parent lock, decode
            // unopened pages straight into the final array. Keep the objects
            // already returned by get(), including any edits to their vertices.
            for (var page : pages) {
                var opened = page.live;
                if (opened == null) page.appendTo(result);
                else result.addAll(opened);
            }
            pages = null;
        } else {
            appendTo(result);
            geometry = null;
            packed = null;
        }
        live = result;
        return result;
    }

    private void appendTo(ArrayList<BakedQuad> result) {
        var codec = LZ4Factory.safeInstance().safeDecompressor();
        int boundary = columns ? BODY * count : 0;
        int length = (rectangular ? RECT_WORDS * Integer.BYTES + 1 : STRIDE) * count;
        var ref = READ.getAndSet(null);
        byte[] bytes = ref == null ? null : ref.get();
        if (bytes == null || bytes.length < length) bytes = new byte[length];
        try {
            if (columns && codec.decompress(geometry.bytes, 0, geometry.bytes.length, bytes, 0, boundary) != boundary)
                throw new IllegalStateException("Truncated furniture geometry");
            if (codec.decompress(packed, 0, packed.length, bytes, boundary, length - boundary) != length - boundary)
                throw new IllegalStateException("Truncated furniture page");
            unpack(ByteBuffer.wrap(bytes, 0, length), result);
        } finally {
            READ.compareAndSet(null, new WeakReference<>(bytes));
        }
    }

    // Exclusive checkout, like the bake buffers. Grow only to the largest page
    // encountered since the last collection. No render thread or atlas references.
    private static final AtomicReference<WeakReference<byte[]>> READ = new AtomicReference<>();

    private void unpack(ByteBuffer data, ArrayList<BakedQuad> result) {
        data.order(ByteOrder.nativeOrder());
        int step = count * Integer.BYTES;
        int positionStep = (columns ? 3 : 5) * step;
        int uvStep = (columns ? 2 : 5) * step;
        int uvStart = (columns ? 13 : 4) * step;
        for (int i = 0; i < count; ++i) {
            int flags = data.get((rectangular ? RECT_WORDS : STORED) * step + i);
            var vertices = new int[WORDS];
            int offset = i * Integer.BYTES;
            int normal = data.getInt(offset);
            int uv = offset + uvStart;
            for (int j = 0; j < WORDS; j += 8, offset += positionStep, uv += uvStep) {
                vertices[j] = data.getInt(offset + step);
                vertices[j + 1] = data.getInt(offset + 2 * step);
                vertices[j + 2] = data.getInt(offset + 3 * step);
                vertices[j + 3] = -1;
                if (rectangular) {
                    // U follows 0,0,2,2 and V follows 0,2,2,0 in either V orientation.
                    int base = i * Integer.BYTES + uvStart;
                    vertices[j + 4] = data.getInt(base + (j < 16 ? 0 : 2 * step));
                    vertices[j + 5] = data.getInt(base + (j == 0 || j == 24 ? step : 3 * step));
                } else {
                    vertices[j + 4] = data.getInt(uv);
                    vertices[j + 5] = data.getInt(uv + step);
                }
                vertices[j + 7] = normal;
            }
            result.add(new BakedQuad(vertices, -1, DIRECTIONS[flags & 7], sprite, (flags & 8) != 0));
        }
    }
}
