package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ForwardingList;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.RandomAccess;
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

    private final TextureAtlasSprite sprite;
    private final int count;
    private byte[] packed;
    private volatile List<BakedQuad> live;

    private PackedQuads(TextureAtlasSprite sprite, int count, byte[] packed) {
        this.sprite = sprite;
        this.count = count;
        this.packed = packed;
    }

    public static List<BakedQuad> pack(List<BakedQuad> source) {
        // Cap scratch space and first access work per model. Reject unfamiliar layouts as a unit.
        if (source == null || source.getClass() != ArrayList.class || source.size() < 24 || source.size() > 1536)
            return source;
        var first = source.getFirst();
        if (first == null || first.getClass() != BakedQuad.class || first.getSprite() == null) return source;
        var sprite = first.getSprite();
        // Group corresponding words across faces for LZ4, then one flag byte per face.
        // This buffer never leaves the JVM. Native order preserves raw position and UV bits.
        int count = source.size();
        var data = ByteBuffer.allocate(STRIDE * count).order(ByteOrder.nativeOrder());
        int step = count * Integer.BYTES;
        int flags = STORED * step;
        for (int i = 0; i < count; i++) {
            var quad = source.get(i);
            if (quad == null || quad.getClass() != BakedQuad.class || quad.getSprite() != sprite
                    || quad.getDirection() == null || quad.getTintIndex() != -1 || !quad.hasAmbientOcclusion())
                return source;
            int[] vertices = quad.getVertices();
            if (vertices == null || vertices.length != WORDS) return source;
            data.put(flags + i, (byte) (quad.getDirection().ordinal() | (quad.isShade() ? 8 : 0)));
            int offset = i * Integer.BYTES;
            int normal = vertices[7];
            data.putInt(offset, normal);
            for (int j = 0; j < WORDS; j += 8, offset += 5 * step) {
                // Only omit white color, zero light and repeated normals after checking each vertex.
                if (vertices[j + 3] != -1 || vertices[j + 6] != 0 || vertices[j + 7] != normal) return source;
                data.putInt(offset + step, vertices[j]);
                data.putInt(offset + 2 * step, vertices[j + 1]);
                data.putInt(offset + 3 * step, vertices[j + 2]);
                data.putInt(offset + 4 * step, vertices[j + 4]);
                data.putInt(offset + 5 * step, vertices[j + 5]);
            }
        }
        byte[] compressed = LZ4Factory.safeInstance().fastCompressor().compress(data.array());
        return compressed.length < data.capacity() ? new PackedQuads(sprite, count, compressed) : source;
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
        byte[] bytes = LZ4Factory.safeInstance().safeDecompressor().decompress(packed, count * STRIDE);
        var data = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder());
        var result = new ArrayList<BakedQuad>(count);
        int step = count * Integer.BYTES;
        for (int i = 0; i < count; ++i) {
            int flags = bytes[STORED * step + i];
            var vertices = new int[WORDS];
            int offset = i * Integer.BYTES;
            int normal = data.getInt(offset);
            for (int j = 0; j < WORDS; j += 8, offset += 5 * step) {
                vertices[j] = data.getInt(offset + step);
                vertices[j + 1] = data.getInt(offset + 2 * step);
                vertices[j + 2] = data.getInt(offset + 3 * step);
                vertices[j + 3] = -1;
                vertices[j + 4] = data.getInt(offset + 4 * step);
                vertices[j + 5] = data.getInt(offset + 5 * step);
                vertices[j + 7] = normal;
            }
            result.add(new BakedQuad(vertices, -1, DIRECTIONS[flags & 7], sprite, (flags & 8) != 0));
        }
        packed = null;
        live = result;
        return result;
    }
}
