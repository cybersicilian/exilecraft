package com.cybersicilian.exile_core.client.terrain;

import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TileEdgesTest {
    @Test void everyLayoutCoversEachPixelOnceAndOnlyBorrowsFromTouchingEdges() {
        for (int mask = 0; mask < 16; mask++) {
            for (int seed = 0; seed < 32; seed++) {
                var shape = TileEdges.shape(mask, seed);
                boolean[] covered = new boolean[256];
                int used = 0;
                for (var patch : shape) {
                    assertTrue(patch.x0() >= 0 && patch.x0() < patch.x1() && patch.x1() <= 16);
                    assertTrue(patch.z0() >= 0 && patch.z0() < patch.z1() && patch.z1() <= 16);
                    if (patch.side() != TileEdges.CENTER) used |= 1 << patch.side();
                    for (int x = patch.x0(); x < patch.x1(); x++) {
                        for (int z = patch.z0(); z < patch.z1(); z++) {
                            assertFalse(covered[z * 16 + x]);
                            covered[z * 16 + x] = true;
                            switch (patch.side()) {
                                case 0 -> assertTrue(z < 3);
                                case 1 -> assertTrue(x >= 13);
                                case 2 -> assertTrue(z >= 13);
                                case 3 -> assertTrue(x < 3);
                                default -> assertEquals(TileEdges.CENTER, patch.side());
                            }
                        }
                    }
                }
                assertEquals(mask, used);
                for (boolean pixel : covered) assertTrue(pixel);
            }
        }
    }

    @Test void positionVariesTheSeamButRebuildingDoesNot() {
        assertEquals(1, TileEdges.shape(0, 42).size());
        assertNotEquals(TileEdges.shape(8, 0), TileEdges.shape(8, 1));
        assertEquals(TileEdges.shape(11, -31), TileEdges.shape(11, -31));
    }

    @Test void croppingKeepsRotatedUvTintLightAndWinding() {
        BakedQuad face = rotated(1);
        int[] before = face.getVertices().clone();
        TileFace top = TileFace.top(List.of(face));
        assertNotNull(top);
        var crop = top.crop(new TileEdges.Patch(1, 13, 2, 16, 6));
        assertArrayEquals(before, face.getVertices());
        assertEquals(0, crop.getTintIndex());
        assertFalse(crop.hasAmbientOcclusion());
        assertTrue(crop.isShade());
        int[] data = crop.getVertices();
        for (int i = 0; i < 4; i++) {
            int start = i * IQuadTransformer.STRIDE;
            int pos = start + IQuadTransformer.POSITION;
            int uv = start + IQuadTransformer.UV0;
            float x = i < 2 ? 13/16f : 1;
            float z = i == 0 || i == 3 ? 2/16f : 6/16f;
            assertEquals(x, Float.intBitsToFloat(data[pos]));
            assertEquals(z, Float.intBitsToFloat(data[pos + 2]));
            assertEquals(0.25f + z / 8, Float.intBitsToFloat(data[uv]));
            assertEquals(0.75f - x / 8, Float.intBitsToFloat(data[uv + 1]));
            assertEquals(0xA000A0, data[start + IQuadTransformer.UV2]);
        }
    }

    @Test void partialAndLayeredModelsAreLeftAlone() {
        assertNull(TileFace.top(List.of()));
        assertNull(TileFace.top(List.of(rotated(1), rotated(1))));
        assertNull(TileFace.top(List.of(rotated(.875f))));
    }

    private static BakedQuad rotated(float height) {
        int[] data = new int[4 * IQuadTransformer.STRIDE];
        for (int i = 0; i < 4; i++) {
            int start = i * IQuadTransformer.STRIDE;
            int pos = start + IQuadTransformer.POSITION;
            int uv = start + IQuadTransformer.UV0;
            float x = i < 2 ? 0 : 1;
            float z = i == 0 || i == 3 ? 0 : 1;
            data[pos] = Float.floatToRawIntBits(x);
            data[pos + 1] = Float.floatToRawIntBits(height);
            data[pos + 2] = Float.floatToRawIntBits(z);
            data[uv] = Float.floatToRawIntBits(.25f + z / 8);
            data[uv + 1] = Float.floatToRawIntBits(.75f - x / 8);
            data[start + IQuadTransformer.UV2] = 0xA000A0;
        }
        return new BakedQuad(data, 0, Direction.UP, null, true, false);
    }
}
