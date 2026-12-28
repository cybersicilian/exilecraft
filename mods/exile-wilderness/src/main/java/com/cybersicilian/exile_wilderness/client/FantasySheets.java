package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import com.cybersicilian.exile_core.client.perf.GeneratedTexture;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * An atlas's maps redrawn in the fantasy map's hand (#3207, after tools/fantasy-map's paint.js): each map's colours
 * are read into a ground class, and the sheet is painted again as parchment washed by its ground, the slopes the map
 * already shades (a map pixel's shade is how it stands against the pixel to its north) laid on as hillshade, the sea a
 * grey-green with ripple lines along the shore, and the coast inked. Ground no map has seen stays bare page.
 *
 * A painted sheet is a texture of {@value #K} texels a map pixel, kept for the most recently drawn {@value #KEEP} maps
 * and painted again when its map changes (checked every {@value #RECHECK_MS} ms while drawn). The ground classes stay
 * with it for the glyphs ({@link FantasyGlyphs}).
 */
final class FantasySheets {
    static final int K = 2, PX = 128, SIZE = PX * K;
    private static final int KEEP = 96;
    private static final long RECHECK_MS = 2000;

    /** The ground a map pixel shows. */
    static final byte NONE = 0, SEA = 1, GRASS = 2, FOREST = 3, SAND = 4, SNOW = 5, STONE = 6, BADLANDS = 7, OTHER = 8;

    /** The wash on each ground, under the shading (RGB); the sea's is its shallows. */
    private static final int[] WASH = {0, 0xA7B6A8, 0xDCD3A2, 0xC8C78F, 0xEBD8A2, 0xF1EDE2, 0xCDC1A2, 0xDDB68A, 0xE2D2A8};
    private static final int DEEP = 0x8FA197, RIPPLE = 0x6F8378, COAST = 0x3B2A18;

    /** One map painted: its texture, the ground under each map pixel, and the map's colours when it was painted. */
    record Painted(ResourceLocation tex, AbstractTexture texture, byte[] ground, int hash, long checked) {}

    private static final Map<Integer, Painted> PAINTED = new LinkedHashMap<>(16, 0.75f, true);

    private FantasySheets() {}

    /** The sheet painted, painting or repainting it if it needs; null while its map hasn't come from the server. */
    @Nullable
    static Painted get(AtlasContents.Sheet s) {
        Minecraft mc = Minecraft.getInstance();
        MapItemSavedData data = mc.level == null ? null : mc.level.getMapData(new MapId(s.id()));
        if (data == null) return PAINTED.get(s.id());
        long now = System.currentTimeMillis();
        Painted had = PAINTED.get(s.id());
        if (had != null && now - had.checked() < RECHECK_MS) return had;
        int hash = Arrays.hashCode(data.colors);
        if (had != null && had.hash() == hash) {
            Painted kept = new Painted(had.tex(), had.texture(), had.ground(), hash, now);
            PAINTED.put(s.id(), kept);
            return kept;
        }
        Painted p = paint(s.id(), data.colors, had, hash, now);
        PAINTED.put(s.id(), p);
        trim();
        return p;
    }

    /** The ground at block (x, z) on this sheet, or {@link #NONE} off it or where it hasn't been seen. */
    static byte ground(AtlasContents.Sheet s, Painted p, double x, double z) {
        int scale = 1 << s.scale();
        int i = (int) Math.floor((x - (s.x() - s.half())) / scale);
        int j = (int) Math.floor((z - (s.z() - s.half())) / scale);
        if (i < 0 || j < 0 || i >= PX || j >= PX) return NONE;
        return p.ground()[i + j * PX];
    }

    /** Lets every painted sheet go, when the player leaves the world. */
    static void clear() {
        for (Painted p : PAINTED.values()) release(p);
        PAINTED.clear();
    }

    private static void trim() {
        Iterator<Painted> it = PAINTED.values().iterator();
        while (PAINTED.size() > KEEP && it.hasNext()) {
            release(it.next());
            it.remove();
        }
    }

    private static void release(Painted p) {
        Minecraft.getInstance().getTextureManager().release(p.tex());
    }

    static byte ground(int colour) {
        int id = (colour & 0xFF) >> 2;
        if (id == 0) return NONE;
        if (id == MapColor.WATER.id) return SEA;
        if (id == MapColor.GRASS.id) return GRASS;
        if (id == MapColor.PLANT.id || id == MapColor.COLOR_GREEN.id) return FOREST;
        if (id == MapColor.SAND.id) return SAND;
        if (id == MapColor.SNOW.id || id == MapColor.ICE.id) return SNOW;
        if (id == MapColor.STONE.id || id == MapColor.DEEPSLATE.id) return STONE;
        if (id == MapColor.COLOR_ORANGE.id || id >= MapColor.TERRACOTTA_WHITE.id && id <= MapColor.TERRACOTTA_BLACK.id) return BADLANDS;
        return OTHER;
    }

    private static Painted paint(int id, byte[] colours, @Nullable Painted had, int hash, long now) {
        byte[] ground = new byte[PX * PX];
        for (int i = 0; i < ground.length; i++) ground[i] = ground(colours[i]);
        var texture = GeneratedTexture.repaint(had == null ? null : had.texture(), SIZE,
                image -> draw(image, ground, colours));
        ResourceLocation tex = had != null ? had.tex() : ResourceLocation.fromNamespaceAndPath("exile_wilderness", "fantasy_sheet/" + Integer.toUnsignedString(id));
        if (had == null) Minecraft.getInstance().getTextureManager().register(tex, texture);
        return new Painted(tex, texture, ground, hash, now);
    }

    private static void draw(NativeImage image, byte[] ground, byte[] colours) {
        for (int j = 0; j < PX; j++) {
            for (int i = 0; i < PX; i++) {
                for (int dy = 0; dy < K; dy++) {
                    for (int dx = 0; dx < K; dx++) {
                        int x = i * K + dx, y = j * K + dy;
                        image.setPixelRGBA(x, y, abgr(texel(ground, colours, i, j, x, y, dx, dy)));
                    }
                }
            }
        }
    }

    /** One texel's ARGB: texel (x, y) of map pixel (i, j), at (dx, dy) inside it. */
    private static int texel(byte[] ground, byte[] colours, int i, int j, int x, int y, int dx, int dy) {
        byte g = ground[i + j * PX];
        if (g == NONE) return 0;
        int shade = colours[i + j * PX] & 3;
        if (g == SEA) {
            int shore = shore(ground, i, j);
            if (shore == 1 && (y + (x >> 3)) % 4 == 0) return 0xFF000000 | RIPPLE;
            if (shore == 2 && (y + (x >> 4)) % 6 == 0) return 0xC0000000 | RIPPLE;
            return 0xFF000000 | mix(WASH[SEA], DEEP, shade == 3 ? 0.9f : shade == 0 ? 0.6f : shade == 1 ? 0.3f : 0f);
        }
        if (coastSide(ground, i, j, dx, dy)) return 0xFF000000 | COAST;
        float lift = switch (shade) { case 2 -> 0.08f; case 0 -> -0.07f; case 3 -> -0.14f; default -> 0f; };
        int wash = WASH[g];
        return 0xFF000000 | (lift >= 0 ? mix(wash, 0xFFF8E8, lift) : mix(wash, 0x5A4630, -lift));
    }

    /** How near land this sea pixel lies: 1 against it, 2 one pixel off, 0 open water. */
    private static int shore(byte[] ground, int i, int j) {
        int near = 0;
        for (int r = 1; r <= 2 && near == 0; r++) {
            for (int dj = -r; dj <= r && near == 0; dj++) {
                for (int di = -r; di <= r; di++) {
                    int a = at(ground, i + di, j + dj);
                    if (a != SEA && a != NONE) {
                        near = r;
                        break;
                    }
                }
            }
        }
        return near;
    }

    /** Whether this texel of a land pixel is on the side that meets the sea: the coast's ink line. */
    private static boolean coastSide(byte[] ground, int i, int j, int dx, int dy) {
        return dx == 0 && at(ground, i - 1, j) == SEA || dx == K - 1 && at(ground, i + 1, j) == SEA
                || dy == 0 && at(ground, i, j - 1) == SEA || dy == K - 1 && at(ground, i, j + 1) == SEA;
    }

    private static int at(byte[] ground, int i, int j) {
        return i < 0 || j < 0 || i >= PX || j >= PX ? NONE : ground[i + j * PX];
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }

    private static int abgr(int argb) {
        return argb & 0xFF00FF00 | (argb & 0xFF) << 16 | (argb >> 16 & 0xFF);
    }
}
