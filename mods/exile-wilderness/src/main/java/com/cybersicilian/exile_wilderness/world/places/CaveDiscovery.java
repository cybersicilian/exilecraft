package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Named caves (Ian, 2026-12-04: "caves, caverns, etc., to have names when relevant"). Underground, a cave biome (the
 * lush caves, the deep dark, Alex's Caves' chasm, the Foxfire Hollows) or a great open chamber in any biome is a place
 * with a name; a plain tunnel is not. One name per kind of cave under each region, so the caves of a kind under a
 * region are one system ("Hazelwynd Grotto" under the Hazelwynd Fells), found again wherever it is entered. Which biome
 * is which kind and how big a chamber must be are data ({@code geography/caves.json}); the name is the region's site
 * namer with the form {@code cave_<kind>} from voices.json, so a kind with no form goes unnamed.
 */
public final class CaveDiscovery {
    static final ResourceLocation DATA = ExileWilderness.id("geography/caves.json");

    /** A named cave here: its kind and the region it lies under. */
    public record Cave(String kind, Region region) {
        /** The key it is recorded under on a player who finds it. */
        public String key() {
            return "cave:" + kind + ":" + region.key().id();
        }
    }

    /** The caves' rules: biome id to kind, how deep is underground, and a cavern's least span and height. */
    record Rules(Map<String, String> biomes, int depth, int span, int height, int reach) {
        static final Rules NONE = new Rules(Map.of(), 8, 28, 10, 48);

        static Rules parse(JsonObject o) {
            Map<String, String> biomes = new HashMap<>();
            o.getAsJsonObject("biomes").entrySet().forEach(e -> biomes.put(e.getKey(), e.getValue().getAsString()));
            return new Rules(Map.copyOf(biomes), num(o, "depth", NONE.depth), num(o, "span", NONE.span),
                    num(o, "height", NONE.height), num(o, "reach", NONE.reach));
        }

        private static int num(JsonObject o, String key, int fallback) {
            return o.has(key) ? o.get(key).getAsInt() : fallback;
        }
    }

    private static volatile Rules rules = Rules.NONE;

    private CaveDiscovery() {
    }

    /** Reads the rules (Places, as the overworld loads); without the data no cave is named. */
    static void load(JsonObject o) {
        try {
            rules = o == null ? Rules.NONE : Rules.parse(o);
        } catch (RuntimeException e) {
            rules = Rules.NONE;
            ExileWilderness.LOGGER.error("Can't read {}: caves go unnamed.", DATA, e);
        }
    }

    /** Whether a position lies well under the ground over it. */
    static boolean underground(ServerLevel level, BlockPos pos) {
        return pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - rules.depth();
    }

    /** The named cave at an underground position, or null: a tunnel, or a region still being worked out. */
    static Cave at(ServerLevel level, Geography g, BlockPos pos) {
        Rules r = rules;
        String biome = level.getBiome(pos).unwrapKey().map(k -> k.location().toString()).orElse("");
        String kind = r.biomes().get(biome);
        if (kind == null && cavern(level, pos, r)) {
            kind = "cavern";
        }
        if (kind == null) {
            return null;
        }
        String k = kind;
        Optional<Region> region = g.regionNow(pos.getX(), pos.getZ());
        return region.map(reg -> new Cave(k, reg)).orElse(null);
    }

    /** The cave's name: as the player first wrote it down, else drawn for its kind and region; null with no form. */
    static String name(ServerPlayer player, Geography g, Cave cave) {
        CompoundTag known = player.getPersistentData().getCompound(PlaceDiscovery.KEY).getCompound(cave.key());
        if (known.contains("name")) {
            return known.getString("name");
        }
        Region r = cave.region();
        return g.siteName("cave_" + cave.kind(), r.x(), r.z(), r);
    }

    /**
     * Whether the open space round a position is a cavern: high enough from floor to roof, and wide both ways through
     * the middle of that height (the second-widest of four spans, so a long passage is not one). Reads only loaded
     * blocks, a few hundred at most.
     */
    static boolean cavern(ServerLevel level, BlockPos pos, Rules r) {
        int up = open(level, pos, 0, 1, 0, r.reach());
        int down = open(level, pos, 0, -1, 0, r.reach());
        if (up + down + 1 < r.height()) {
            return false;
        }
        BlockPos mid = new BlockPos(pos.getX(), pos.getY() + (up - down) / 2, pos.getZ());
        int[] spans = {
                open(level, mid, 1, 0, 0, r.reach()) + open(level, mid, -1, 0, 0, r.reach()),
                open(level, mid, 0, 0, 1, r.reach()) + open(level, mid, 0, 0, -1, r.reach()),
                diagonal(open(level, mid, 1, 0, 1, r.reach()) + open(level, mid, -1, 0, -1, r.reach())),
                diagonal(open(level, mid, 1, 0, -1, r.reach()) + open(level, mid, -1, 0, 1, r.reach()))};
        Arrays.sort(spans);
        return spans[2] + 1 >= r.span();
    }

    /** A diagonal run's length in blocks (each step is √2 long). */
    private static int diagonal(int steps) {
        return (int) Math.round(steps * Math.sqrt(2));
    }

    /** How many open blocks (air, water, plants) run from a position one way, up to a reach; stops at an unloaded one. */
    private static int open(ServerLevel level, BlockPos from, int dx, int dy, int dz, int reach) {
        BlockPos.MutableBlockPos m = from.mutable();
        for (int i = 1; i <= reach; i++) {
            m.move(dx, dy, dz);
            if (!level.isLoaded(m) || level.getBlockState(m).blocksMotion()) {
                return i - 1;
            }
        }
        return reach;
    }
}
