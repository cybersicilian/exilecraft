package com.cybersicilian.exile_wilderness.world.rings;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * Sub-biomes (#1670, docs/biome-expansion.md § 3f): real biomes 64 to 128 blocks across, laid as blobs inside a parent
 * after the rings have named the column, so a Bluebell Wood is a patch of a forest and never a slot of its own. From
 * the ring data's {@code sub_biomes}:
 * <pre>[ { "biome": "exile_wilderness:bluebell_wood", "inside": ["#minecraft:is_forest"], "size": 96, "chance": 0.25 } ]</pre>
 * The world is cut into squares of twice {@code size}; a square holds a blob with probability {@code chance}, its
 * centre jittered within the square's middle half and its edge wobbling between 0.75 and 1.25 of {@code size} / 2, so
 * blobs never touch their square's edge or each other. A column inside a blob whose ring-named biome is one of the
 * blob's parents takes the sub-biome; the blob is clipped to its parents, so it follows the forest's edge. The first
 * row that takes a column wins. Each sub-biome is in {@code #exile_wilderness:own_slot} and palette-only: the climate
 * map never returns it and slot sharing never deals it.
 */
record SubBiomes(long seed, List<Sub> subs) {
    static final SubBiomes NONE = new SubBiomes(0, List.of());

    /** One sub-biome: its biome, its parents, its blob size in blocks and how often a square holds one. */
    record Sub(Holder<Biome> biome, Set<Holder<Biome>> inside, int size, float chance, int salt) {
    }

    boolean on() {
        return !subs.isEmpty();
    }

    /** The sub-biome at block (x, z) over a column the rings named {@code parent}, or null. */
    @Nullable
    Holder<Biome> at(int x, int z, Holder<Biome> parent) {
        for (Sub s : subs) {
            if (s.inside().contains(parent) && within(s, x, z)) {
                return s.biome();
            }
        }
        return null;
    }

    private boolean within(Sub s, int x, int z) {
        int square = s.size() * 2;
        int cx = Math.floorDiv(x, square);
        int cz = Math.floorDiv(z, square);
        long h = mix(seed ^ ((long) s.salt() * 0x9E3779B97F4A7C15L) ^ ((long) cx * 0x632BE59BD9B4E019L) ^ ((long) cz * 0x85157AF5L));
        if ((h >>> 40) / (double) (1L << 24) >= s.chance()) {
            return false;
        }
        double jx = ((h >>> 8) & 0xFFFF) / 65535.0 - 0.5;
        double jz = ((h >>> 24) & 0xFFFF) / 65535.0 - 0.5;
        double mx = cx * (double) square + square * (0.5 + jx * 0.5);
        double mz = cz * (double) square + square * (0.5 + jz * 0.5);
        double dx = x - mx;
        double dz = z - mz;
        double angle = Math.atan2(dz, dx);
        double phase = (h & 0xFF) / 255.0 * Math.PI * 2;
        double wobble = 1.0 + 0.15 * Math.sin(angle * 3 + phase) + 0.1 * Math.sin(angle * 5 - phase * 2);
        double r = s.size() * 0.5 * wobble;
        return dx * dx + dz * dz < r * r;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 33)) * 0xFF51AFD7ED558CCDL;
        z = (z ^ (z >>> 33)) * 0xC4CEB9FE1A85EC53L;
        return z ^ (z >>> 33);
    }

    /**
     * Reads {@code sub_biomes}; {@code resolve} turns ids and #tags into the biomes the climate map has (a sub-biome or
     * parent the run lacks is skipped). NONE when the array is absent or no row resolves.
     */
    static SubBiomes parse(long seed, @Nullable JsonArray json, Function<JsonArray, List<Holder<Biome>>> resolve) {
        if (json == null) {
            return NONE;
        }
        List<Sub> subs = new ArrayList<>();
        int salt = 0;
        for (JsonElement e : json) {
            JsonObject o = e.getAsJsonObject();
            if (!o.has("biome")) {
                continue; // a comment row
            }
            JsonArray id = new JsonArray();
            id.add(GsonHelper.getAsString(o, "biome"));
            List<Holder<Biome>> biome = resolve.apply(id);
            List<Holder<Biome>> inside = resolve.apply(GsonHelper.getAsJsonArray(o, "inside"));
            salt++;
            if (biome.isEmpty() || inside.isEmpty()) {
                continue;
            }
            subs.add(new Sub(biome.get(0), Set.copyOf(inside), Mth.clamp(GsonHelper.getAsInt(o, "size", 96), 16, 512),
                    GsonHelper.getAsFloat(o, "chance", 0.25f), salt));
        }
        return subs.isEmpty() ? NONE : new SubBiomes(seed, List.copyOf(subs));
    }
}
