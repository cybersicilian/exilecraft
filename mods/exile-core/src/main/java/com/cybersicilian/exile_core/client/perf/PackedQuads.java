package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ForwardingList;
import java.nio.ByteBuffer;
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
    private static final int STRIDE = WORDS * Integer.BYTES + 1;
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
        var data = ByteBuffer.allocate(STRIDE * source.size());
        for (var quad : source) {
            if (quad == null || quad.getClass() != BakedQuad.class || quad.getSprite() != sprite
                    || quad.getDirection() == null || quad.getTintIndex() != -1 || !quad.hasAmbientOcclusion())
                return source;
            int[] vertices = quad.getVertices();
            if (vertices == null || vertices.length != WORDS) return source;
            data.put((byte) (quad.getDirection().ordinal() | (quad.isShade() ? 8 : 0)));
            for (int vertex : vertices) data.putInt(vertex);
        }
        byte[] compressed = LZ4Factory.safeInstance().fastCompressor().compress(data.array());
        return compressed.length < data.capacity() ? new PackedQuads(sprite, source.size(), compressed) : source;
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
        var data = ByteBuffer.wrap(LZ4Factory.safeInstance().safeDecompressor().decompress(packed, count * STRIDE));
        var result = new ArrayList<BakedQuad>(count);
        for (int i = 0; i < count; ++i) {
            int flags = data.get();
            var vertices = new int[WORDS];
            for (int j = 0; j < WORDS; ++j) vertices[j] = data.getInt();
            result.add(new BakedQuad(vertices, -1, DIRECTIONS[flags & 7], sprite, (flags & 8) != 0));
        }
        packed = null;
        live = result;
        return result;
    }
}
