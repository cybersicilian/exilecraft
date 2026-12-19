package com.cybersicilian.exile_wilderness.world.site;

import com.cybersicilian.exile_core.world.gen.WayworksTowns;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One freestanding site built by Wayworks (#3488; wayworks sites.py): a tower, a keep, a camp, a dungeon or a natural
 * feature. Each start gets its own, made from its seed by the host's Wayworks helper while the world is played
 * ({@link WayworksTowns#site}); a host without the helper, or a site not made in time, takes one of the compiled
 * library ({@code structure/wayworks_site/<kind>/<variant>_<n>.nbt}, their depths in {@code wayworks/sites.json}).
 * The site stands on dry ground with its layer {@code depth} on the median ground under it, turned a random quarter.
 *
 * <pre>
 * {"type": "exile_wilderness:wayworks_site", "kinds": ["grove", "rocks", "pond"], "variant": "taiga",
 *  "foundation": {"Name": "minecraft:cobblestone"}, "loot": "minecraft:chests/simple_dungeon", "biomes": "#minecraft:is_taiga", "step": "surface_structures",
 *  "spawn_overrides": {}, "terrain_adaptation": "none"}
 * </pre>
 * {@code biome_loot} names other tables by biome tag; the first that takes the start's biome wins over {@code loot}.
 * {@code kinds} are drawn from evenly by the start's seed; without {@code variant} the seed picks one.
 */
public final class WayworksSiteStructure extends Structure {
    public static final MapCodec<WayworksSiteStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.listOf(1, 32).fieldOf("kinds").forGetter(s -> s.kinds),
            Codec.STRING.optionalFieldOf("variant").forGetter(s -> s.variant),
            BlockState.CODEC.optionalFieldOf("foundation").forGetter(s -> s.foundation),
            ResourceLocation.CODEC.optionalFieldOf("loot").forGetter(s -> s.loot),
            BiomeLoot.CODEC.listOf().optionalFieldOf("biome_loot", List.of()).forGetter(s -> s.biomeLoot),
            Codec.STRING.listOf().optionalFieldOf("drape", List.of()).forGetter(s -> s.drape),
            Codec.STRING.listOf().optionalFieldOf("low", List.of()).forGetter(s -> s.low)
    ).apply(i, WayworksSiteStructure::new));

    /** The loot table a site gets in the biomes of a tag. */
    record BiomeLoot(TagKey<Biome> biomes, ResourceLocation loot) {
        static final Codec<BiomeLoot> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.hashedCodec(Registries.BIOME).fieldOf("biomes").forGetter(BiomeLoot::biomes),
                ResourceLocation.CODEC.fieldOf("loot").forGetter(BiomeLoot::loot)).apply(i, BiomeLoot::new));
    }

    /** How long a start waits for the host's helper before it takes a library site. */
    private static final long WAIT_MILLIS = Long.getLong("exile.wayworks.siteWait", 3_000L);
    private static final String INDEX = "/data/exile_wilderness/wayworks/sites.json";
    private static final int STEP = 5;
    private static volatile Map<String, Integer> library;

    final List<String> kinds;
    final Optional<String> variant;
    final Optional<BlockState> foundation;
    /** The loot table its chests and barrels get; Wayworks leaves them empty. */
    final Optional<ResourceLocation> loot;
    final List<BiomeLoot> biomeLoot;
    /** Kinds draped over the land column by column (loose natural features), so they follow a slope. */
    final List<String> drape;
    /** Kinds seated on the lowest ground under them and not the middle: a pool must not stand proud of a slope. */
    final List<String> low;

    public WayworksSiteStructure(StructureSettings settings, List<String> kinds, Optional<String> variant,
                                 Optional<BlockState> foundation, Optional<ResourceLocation> loot,
                                 List<BiomeLoot> biomeLoot, List<String> drape, List<String> low) {
        super(settings);
        this.drape = drape;
        this.low = low;
        this.loot = loot;
        this.biomeLoot = biomeLoot;
        this.kinds = kinds;
        this.variant = variant;
        this.foundation = foundation;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        var gen = ctx.chunkGenerator();
        int top = gen.getFirstOccupiedHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        int floor = gen.getFirstOccupiedHeight(cx, cz, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
        if (top != floor || top < gen.getSeaLevel()) {
            return Optional.empty(); // water, or a hollow under the sea's level
        }
        // The biome is checked before the helper is asked: a set of one structure per habitat tries each of them at
        // every start, and each try used to have a site made that the biome then refused.
        Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(cx), QuartPos.fromBlock(top),
                QuartPos.fromBlock(cz), ctx.randomState().sampler());
        if (!ctx.validBiome().test(biome)) {
            return Optional.empty();
        }
        long seed = WayworksTowns.seed(ctx.seed(), chunk.x, chunk.z) ^ kinds.hashCode() * 0x9E3779B97F4A7C15L;
        String kind = kinds.get((int) Math.floorMod(seed >>> 17, (long) kinds.size()));
        boolean inn = kind.equals("tavern");
        var home = com.cybersicilian.exile_core.world.locality.Locality.region(biome);   // the inn's tradition suits the ground (#3630)
        String style = WayworksTowns.tradition(ctx.seed(), cx, cz, home == null ? null : home.name());
        Optional<WayworksTowns.Site> made = inn ? Optional.of(new WayworksTowns.Site(
                ResourceLocation.fromNamespaceAndPath("exile_command", "wayworks_inn/" + style), 2))
                : WayworksTowns.site(kind, variant.orElse("-"), seed, WAIT_MILLIS)
                .or(() -> fromLibrary(kind, variant, seed));
        if (made.isEmpty()) {
            return Optional.empty();
        }
        var templates = ctx.structureTemplateManager();
        StructureTemplate t = templates.get(made.get().template()).orElse(null);
        if (t == null || t.getSize().getX() < 1 || Math.max(t.getSize().getX(), t.getSize().getZ()) / 2 > TemplateSiteStructure.MAX_HALF) {
            return Optional.empty();
        }
        int half = Math.max(t.getSize().getX(), t.getSize().getZ()) / 2;
        int n = 0;
        int[] heights = new int[(2 * (half / STEP) + 1) * (2 * (half / STEP) + 1)];
        for (int i = -half / STEP; i <= half / STEP; i++) {
            for (int j = -half / STEP; j <= half / STEP; j++) {
                heights[n++] = gen.getFirstOccupiedHeight(cx + i * STEP, cz + j * STEP, Heightmap.Types.OCEAN_FLOOR_WG,
                        ctx.heightAccessor(), ctx.randomState());
            }
        }
        Arrays.sort(heights, 0, n);
        int depth = made.get().depth();
        boolean draped = drape.contains(kind);
        // A rigid gate cannot be buried in a bank. Reject cliffs and deep water, and
        // give the entrance a bias toward the uphill side without raising an entire pad.
        boolean built = switch (kind) {
            case "tower", "keep", "camp" -> true;
            default -> false;
        };
        if (built && (heights[0] < gen.getSeaLevel()-1 || heights[n-1]-heights[0] > (kind.equals("camp") ? 2 : 6)))
            return Optional.empty();
        if (inn && (heights[0] < gen.getSeaLevel() || heights[n-1]-heights[0] > 10)) return Optional.empty();
        int baseY = heights[low.contains(kind) ? 0 : built ? n * 3 / 4 : n / 2] + 1 - depth;
        Rotation rotation = Rotation.getRandom(ctx.random());
        ResourceLocation id = made.get().template();
        BlockPos pos = TemplateSitePiece.origin(t.getSize(), new BlockPos(cx, baseY, cz));
        // The templates carry their own air (a tower's rooms, a dungeon's cells), so the plot is not cleared.
        var footing = kind.equals("camp") ? Optional.of(net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()) : foundation;
        var piece = new TemplateSitePiece(templates, id, pos, rotation, inn, draped ? Optional.empty() : footing)
                .withLoot(biomeLoot.stream().filter(l -> biome.is(l.biomes)).map(BiomeLoot::loot).findFirst().or(() -> loot).orElse(null));
        if (inn && !piece.asInn().followLand(ctx)) return Optional.empty();
        return Optional.of(new GenerationStub(pos, builder -> builder.addPiece(draped ? piece.draped(depth) : piece)));
    }

    /** A library site of the kind (and variant, when one is asked for), picked by the seed. */
    static Optional<WayworksTowns.Site> fromLibrary(String kind, Optional<String> variant, long seed) {
        String prefix = kind + "/" + variant.map(v -> v + "_").orElse("");
        List<Map.Entry<String, Integer>> fit = new ArrayList<>();
        for (Map.Entry<String, Integer> e : library().entrySet()) {
            if (e.getKey().startsWith(prefix)) fit.add(e);
        }
        if (fit.isEmpty()) {
            return Optional.empty();
        }
        Map.Entry<String, Integer> pick = fit.get((int) Math.floorMod(seed >>> 29, (long) fit.size()));
        return Optional.of(new WayworksTowns.Site(
                ResourceLocation.fromNamespaceAndPath("exile_wilderness", "wayworks_site/" + pick.getKey()), pick.getValue()));
    }

    private static Map<String, Integer> library() {
        Map<String, Integer> lib = library;
        if (lib == null) {
            lib = new TreeMap<>();
            try (var in = WayworksSiteStructure.class.getResourceAsStream(INDEX)) {
                if (in != null) {
                    for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                        lib.put(e.getKey(), e.getValue().getAsInt());
                    }
                }
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
            library = lib;
        }
        return lib;
    }

    @Override
    public StructureType<?> type() {
        return TemplateSites.WAYWORKS_SITE.get();
    }
}
