package com.cybersicilian.exile_command.role.growth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * {@code exile_command:settlement}: a settlement of one {@link Settlements.Size} on a town layout (#131, #2508). The
 * start draws a layout for its culture that suits the biome at the chunk's middle ({@link Blueprints#layoutFor}), plans
 * its first buildings on the ground there ({@link TownPlan}), and gives up where the hall finds no dry, fairly level
 * ground. {@code min_radius} and {@code max_radius} keep it inside a band of distance from the Foundry (hubs stay out of
 * the Wake and the Outlands); {@code act} is the latest act its first stages may need (the ledger act of their blocks,
 * Act 0 or 1 for every converted plan). {@code site} {@code cavern} lays it out on a cave floor in the deepslate instead,
 * in a chamber with a stair up to the ground ({@link CavernPiece}, #2661). Where it stands is the structure set's placement.
 */
public final class SettlementStructure extends Structure {
    public static final MapCodec<SettlementStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Settlements.Size.CODEC.fieldOf("size").forGetter(s -> s.size),
            Codec.STRING.optionalFieldOf("culture", "settler").forGetter(s -> s.culture),
            Codec.INT.optionalFieldOf("min_radius", 0).forGetter(s -> s.minRadius),
            Codec.INT.optionalFieldOf("max_radius", Integer.MAX_VALUE).forGetter(s -> s.maxRadius),
            Codec.INT.optionalFieldOf("act", 1).forGetter(s -> s.act),
            Settlements.Site.CODEC.optionalFieldOf("site", Settlements.Site.SURFACE).forGetter(s -> s.site)
    ).apply(i, SettlementStructure::new));

    final Settlements.Size size;
    final String culture;
    final int minRadius, maxRadius, act;
    final Settlements.Site site;

    public SettlementStructure(StructureSettings settings, Settlements.Size size, String culture, int minRadius, int maxRadius,
                               int act, Settlements.Site site) {
        super(settings);
        this.size = size;
        this.culture = culture;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
        this.act = act;
        this.site = site;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        double r = Math.hypot(x, z);
        if (r < minRadius || r > maxRadius) return Optional.empty();
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();
        int y = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
        Holder<Biome> above = ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), noise.sampler());
        if (above.is(BiomeTags.IS_OCEAN) || above.is(BiomeTags.IS_RIVER) || above.is(BiomeTags.IS_BEACH)) return Optional.empty();
        long seed = ctx.seed() ^ chunk.toLong() * 0x9E3779B97F4A7C15L;
        boolean cavern = site == Settlements.Site.CAVERN;
        OptionalInt deep = cavern ? CavernPiece.floor(gen, x, z, height, noise, y, seed) : OptionalInt.empty();
        if (cavern && deep.isEmpty()) return Optional.empty();
        // A cavern town's layout suits the cave's own biome (dripstone, lush caves), a surface town's the ground's.
        Holder<Biome> biome = cavern ? ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(deep.getAsInt()),
                QuartPos.fromBlock(z), noise.sampler()) : above;
        Optional<Blueprints.Layout> layout = Blueprints.INSTANCE.layoutFor(culture, Blueprints.biome(biome), seed);
        if (layout.isEmpty()) return Optional.empty();
        TownPlan.Ground ground = cavern ? TownPlan.flat(deep.getAsInt()) : new TownPlan.Ground() {
            @Override
            public int surface(int gx, int gz) {
                return gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, height, noise) + 1;
            }

            @Override
            public boolean wet(int gx, int gz) {
                return gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.OCEAN_FLOOR_WG, height, noise)
                        < gen.getFirstOccupiedHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
            }
        };
        List<TownPlan.Lot> lots = TownPlan.plan(layout.get(), size, x, z, act, seed, Blueprints.INSTANCE::get, ground);
        if (lots.isEmpty()) return Optional.empty();
        Blueprints.Layout chosen = layout.get();
        List<SettlementPiece> buildings = new ArrayList<>();
        for (int i = 0; i < lots.size(); i++) buildings.add(new SettlementPiece(lots.get(i), i == 0, chosen.id(), size, cavern));
        // The hollow is cut before the buildings stand in it: pieces lay out in the order they were added.
        List<CavernPiece> hollow = cavern ? CavernPiece.hollow(buildings, deep.getAsInt(), gen, height, noise) : List.of();
        return Optional.of(new GenerationStub(lots.get(0).middle(), builder -> {
            hollow.forEach(builder::addPiece);
            buildings.forEach(builder::addPiece);
        }));
    }

    @Override
    public StructureType<?> type() {
        return Settlements.STRUCTURE.get();
    }
}
