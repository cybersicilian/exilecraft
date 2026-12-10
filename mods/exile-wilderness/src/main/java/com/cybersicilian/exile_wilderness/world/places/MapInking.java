package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.MapInk;
import com.cybersicilian.exile_wilderness.geo.Region;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The map hook's side in the world: reads the ground's height (ignoring leaves, so forests don't break into
 * contours) at a map pixel and its west and north neighbours, and the region there, and asks {@link MapInk} for the
 * shade. Until the holder carries a compass and chain (the survey layers, {@link Survey#layers}) only the outline goes
 * down: coasts, water and your path, on plain land. Water and blank pixels keep vanilla's ink. Only loaded chunks are read; a neighbour that isn't loaded counts
 * as level with the pixel. Borders are drawn on overworld maps only, where the regions are. Under a ceiling (the
 * Undergarden, the Nether, the Core) the ground is the floor of the highest open space ({@link CaveFloor}, #2766), not
 * vanilla's noise, and solid rock stays blank.
 */
public final class MapInking {
    private static final int WATER = MapColor.WATER.id;
    /** The outline's two inks: parchment-coloured land, and the darkest shade of it. */
    private static final byte LAND = (byte) (MapColor.SAND.id << 2 | MapInk.Shade.NORMAL.ordinal());
    private static final byte INK = (byte) (MapColor.SAND.id << 2 | MapInk.Shade.LOWEST.ordinal());
    private static Held last;

    private MapInking() {
    }

    public static byte ink(Level level, Entity viewer, MapItemSavedData data, int px, int pz, byte packed) {
        if (!(level instanceof ServerLevel server)) {
            return packed;
        }
        int bpp = 1 << data.scale;
        // Vanilla's own pixel-to-block sum (MapItem.update), so the samples line up with what it drew.
        int x = (data.centerX / bpp + px - 64) * bpp;
        int z = (data.centerZ / bpp + pz - 64) * bpp;
        boolean below = server.dimensionType().hasCeiling();
        int here = Integer.MIN_VALUE;
        if (below) {
            // Under a ceiling vanilla draws dirt-and-stone noise: draw the floor instead, rock left blank (#2766).
            CaveFloor.Floor floor = CaveFloor.at(server, x, z);
            if (floor == null) {
                return packed;
            }
            packed = floor.rock() ? 0 : (byte) (floor.colour().id << 2 | MapInk.Shade.NORMAL.ordinal());
            here = floor.rock() ? Integer.MIN_VALUE : floor.y();
        }
        int colour = (packed & 0xFF) >> 2;
        if (colour == 0 || colour == WATER) {
            return packed;
        }
        if (viewer instanceof ServerPlayer player && !layers(player).contains(Layer.TERRAIN)) {
            return outline(player, data, px, pz, bpp);
        }
        if (!below) {
            here = height(server, x, z, Integer.MIN_VALUE);
        }
        if (here == Integer.MIN_VALUE) {
            return packed;
        }
        int west = below ? CaveFloor.height(server, x - bpp, z, here) : height(server, x - bpp, z, here);
        int north = below ? CaveFloor.height(server, x, z - bpp, here) : height(server, x, z - bpp, here);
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

    /**
     * Plain land; ink on a pixel by water and on the one you stand on. Ink already down (a path) stays, and so does a
     * pixel drawn finer by someone with the terrain layer ({@link MapInk#finerThanOutline}, #520).
     */
    private static byte outline(ServerPlayer player, MapItemSavedData data, int px, int pz, int bpp) {
        byte had = data.colors[px + pz * 128];
        if (MapInk.finerThanOutline((had & 0xFF) >> 2, MapInk.Shade.values()[had & 3], MapColor.SAND.id, WATER)) {
            return had;
        }
        boolean you = Math.floorDiv(player.getBlockX() - data.centerX, bpp) + 64 == px
                && Math.floorDiv(player.getBlockZ() - data.centerZ, bpp) + 64 == pz;
        if (you || data.colors[px + pz * 128] == INK || water(data, px - 1, pz) || water(data, px + 1, pz)
                || water(data, px, pz - 1) || water(data, px, pz + 1)) {
            return INK;
        }
        return LAND;
    }

    private static boolean water(MapItemSavedData data, int px, int pz) {
        return px >= 0 && pz >= 0 && px < 128 && pz < 128 && (data.colors[px + pz * 128] & 0xFF) >> 2 == WATER;
    }

    /** The holder's survey layers, worked out once a tick: inking asks for every pixel. */
    private static Set<Layer> layers(ServerPlayer player) {
        Held held = last;
        if (held == null || held.tick() != player.tickCount || !held.player().equals(player.getUUID())) {
            last = held = new Held(player.getUUID(), player.tickCount, Survey.layers(player));
        }
        return held.layers();
    }

    private record Held(UUID player, int tick, Set<Layer> layers) {
    }

    private static int height(ServerLevel level, int x, int z, int otherwise) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk == null ? otherwise : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
    }
}
