package com.cybersicilian.exile_core.client.terrain;

import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** Sample the baked top in world coordinates, including any rotation or UV inset from the resource pack. */
final class TileFace {
    private static final int STEP = IQuadTransformer.STRIDE;
    private static final int POS = IQuadTransformer.POSITION;
    private static final int UV = IQuadTransformer.UV0;
    private final BakedQuad face;
    private final int[] corners = new int[4];

    private TileFace(BakedQuad face) { this.face = face; }

    // Partial, layered and non-cube models keep their own geometry.
    static TileFace top(List<BakedQuad> quads) {
        if (quads.size() != 1) return null;
        BakedQuad face = quads.getFirst();
        int[] raw = face.getVertices();
        if (face.getDirection() != Direction.UP || raw.length != 4 * STEP) return null;
        TileFace tile = new TileFace(face);
        int seen = 0;
        for (int i = 0; i < raw.length; i += STEP) {
            float x = value(raw, i + POS), z = value(raw, i + POS + 2);
            if (value(raw, i + POS + 1) != 1 || (x != 0 && x != 1) || (z != 0 && z != 1)) return null;
            int corner = (int) x + 2 * (int) z;
            tile.corners[corner] = i;
            seen |= 1 << corner;
        }
        return seen == 15 ? tile : null;
    }

    BakedQuad crop(TileEdges.Patch patch) {
        int[] raw = face.getVertices();
        int[] out = raw.clone();
        for (int i = 0; i < raw.length; i += STEP) {
            float x = (value(raw, i + POS) == 0 ? patch.x0() : patch.x1()) / 16f;
            float z = (value(raw, i + POS + 2) == 0 ? patch.z0() : patch.z1()) / 16f;
            out[i + POS] = Float.floatToRawIntBits(x);
            out[i + POS + 2] = Float.floatToRawIntBits(z);
            for (int uv = UV; uv <= UV + 1; uv++) {
                float north = lerp(value(raw, corners[0] + uv), value(raw, corners[1] + uv), x);
                float south = lerp(value(raw, corners[2] + uv), value(raw, corners[3] + uv), x);
                out[i + uv] = Float.floatToRawIntBits(lerp(north, south, z));
            }
        }
        return new BakedQuad(out, face.getTintIndex(), Direction.UP, face.getSprite(),
                face.isShade(), face.hasAmbientOcclusion());
    }

    private static float value(int[] data, int i) { return Float.intBitsToFloat(data[i]); }
    private static float lerp(float a, float b, float t) { return a + t * (b - a); }
}
