package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.MapInk;
import com.cybersicilian.exile_wilderness.geo.Region;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The map hook's side in the world: reads the ground's height (ignoring leaves, so forests don't break into
 * contours) at a map pixel and its west and north neighbours, and the region there, and asks {@link MapInk} for the
 * shade. Water and blank pixels keep vanilla's ink. Only loaded chunks are read; a neighbour that isn't loaded counts
 * as level with the pixel. Borders are drawn on overworld maps only, where the regions are.
 */
public final class MapInking {
    private static final int WATER = MapColor.WATER.id;

    private MapInking() {
    }

    public static byte ink(Level level, MapItemSavedData data, int px, int pz, byte packed) {
        int colour = (packed & 0xFF) >> 2;
        if (colour == 0 || colour == WATER || !(level instanceof ServerLevel server)) {
            return packed;
        }
        int bpp = 1 << data.scale;
        // Vanilla's own pixel-to-block sum (MapItem.update), so the samples line up with what it drew.
        int x = (data.centerX / bpp + px - 64) * bpp;
        int z = (data.centerZ / bpp + pz - 64) * bpp;
        int here = height(server, x, z, Integer.MIN_VALUE);
        if (here == Integer.MIN_VALUE) {
            return packed;
        }
        int west = height(server, x - bpp, z, here);
        int north = height(server, x, z - bpp, here);
        int parity = (px + pz) & 1;
        boolean border = false;
        Geography g = Places.of(server);
        if (g != null) {
            // Never wait on the server thread: a border not yet worked out is inked on a later pass.
            Region.Key k = g.keyNow(x, z).orElse(null);
            Region.Key kw = g.keyNow(x - bpp, z).orElse(null);
            Region.Key kn = g.keyNow(x, z - bpp).orElse(null);
            if (k != null && kw != null && kn != null) {
                border = MapInk.border(k, kw, kn, k.ring(), kw.ring(), kn.ring(), parity);
            }
        }
        MapInk.Shade shade = MapInk.land(here, west, north, bpp, parity, border);
        return (byte) (colour << 2 | shade.ordinal());
    }

    private static int height(ServerLevel level, int x, int z, int otherwise) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk == null ? otherwise : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
    }
}
