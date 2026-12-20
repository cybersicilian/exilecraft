package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_core.rockhound.CrystalNestBlockEntity;
import com.cybersicilian.exile_core.rockhound.CrystalNests;
import com.cybersicilian.exile_core.rockhound.NestFind;
import com.cybersicilian.exile_wilderness.entity.Crystalback;
import com.cybersicilian.exile_wilderness.entity.GemCritterHomes;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A gem pocket (#1513, docs/gemstones.md § Gem pockets; Terraria's gem caves): a small closed vug in a gem home's rock,
 * a squat hollow whose shell is lined with the gem's crystal block where it has one (amethyst, Quark's corundum,
 * quartz) and otherwise left as the home's own stone, with a few of Exile Core's crystal nests on its walls, which
 * light it and break into the gem's rough. Where the gem has a crystalback ({@code critter}, #1514), one of that gem
 * lives on the pocket's floor: kept for good (a pocket's resident, not an ambient passer-by), and as finite as the
 * nests, since it neither breeds nor regrows.
 *
 * <p>It digs only where the origin is the home's rock ({@code in}), the whole shell is solid (it never breaks into a
 * cave, water or a structure's unbreakable blocks) and {@code cover} blocks of ground lie over it, so no pocket opens at
 * the surface (the Wake's surface stays as it is). {@code tools/gen_gem_pockets.py} writes one configuration per home
 * from {@code docs/progression/gems.json}'s {@code pocket} fields.
 */
public final class GemPocketFeature extends Feature<GemPocketFeature.Config> {
    /** How much flatter than round the hollow is: a vug is wider than it is tall. */
    private static final double SQUAT = 1.6;

    public GemPocketFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();
        Config cfg = ctx.config();
        int r = cfg.radius().sample(random);
        if (!level.getBlockState(origin).is(cfg.in())
                || origin.getY() + r + cfg.cover() > level.getHeight(Heightmap.Types.WORLD_SURFACE, origin.getX(), origin.getZ())) {
            return false;
        }
        List<BlockPos> hollow = new ArrayList<>();
        Set<BlockPos> shell = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-r - 1, -r - 1, -r - 1), origin.offset(r + 1, r + 1, r + 1))) {
            int dx = p.getX() - origin.getX(), dy = p.getY() - origin.getY(), dz = p.getZ() - origin.getZ();
            double d = dx * dx + dy * dy * SQUAT + dz * dz;
            if (d > (r + 1) * (r + 1)) continue;
            BlockState here = level.getBlockState(p);
            if (!here.isSolid() || here.getDestroySpeed(level, p) < 0 || here.hasBlockEntity()) return false;
            (d <= r * r ? hollow : shell).add(p.immutable());
        }
        for (BlockPos p : hollow) level.setBlock(p, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        cfg.lining().ifPresent(lining -> {
            for (BlockPos p : shell) if (level.getBlockState(p).is(cfg.in())) level.setBlock(p, lining.getState(random, p), Block.UPDATE_CLIENTS);
        });
        nests(level, random, cfg, hollow, shell);
        cfg.critter().flatMap(GemCritterHomes::of).ifPresent(home -> critter(level, random, home, hollow, shell));
        return true;
    }

    /** One crystalback of the pocket's gem, standing on a free spot of its floor (none when no spot is free). */
    private static void critter(WorldGenLevel level, RandomSource random, GemCritterHomes.Home home, List<BlockPos> hollow,
                                Set<BlockPos> shell) {
        List<BlockPos> floor = hollow.stream()
                .filter(p -> shell.contains(p.below()) && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir())
                .toList();
        if (floor.isEmpty()) return;
        Crystalback critter = WildEntities.CRYSTALBACK.get().create(level.getLevel());
        if (critter == null) return;
        BlockPos at = floor.get(random.nextInt(floor.size()));
        critter.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
        critter.setGem(home);
        critter.setPersistenceRequired();
        EventHooks.finalizeMobSpawn(critter, level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        level.addFreshEntityWithPassengers(critter);
    }

    /** Sets up to the config's count of nests on the hollow's walls, floor and roof, each pointing into the hollow. */
    private static void nests(WorldGenLevel level, RandomSource random, Config cfg, List<BlockPos> hollow, Set<BlockPos> shell) {
        int left = cfg.nests().sample(random);
        List<BlockPos> spots = new ArrayList<>(hollow);
        for (int i = spots.size() - 1; i >= 0 && left > 0; i--) {   // a partial shuffle: each spot tried once
            int j = random.nextInt(i + 1);
            BlockPos p = spots.get(j);
            spots.set(j, spots.get(i));
            Optional<Direction> on = onShell(p, shell, random);
            if (on.isEmpty()) continue;
            level.setBlock(p, CrystalNests.BLOCK.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, on.get().getOpposite()),
                    Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(p) instanceof CrystalNestBlockEntity nest) nest.set(cfg.find());
            left--;
        }
    }

    /** A face of {@code p} that touches the shell (a random one, when several do). */
    private static Optional<Direction> onShell(BlockPos p, Set<BlockPos> shell, RandomSource random) {
        List<Direction> faces = new ArrayList<>();
        for (Direction d : Direction.values()) if (shell.contains(p.relative(d))) faces.add(d);
        return faces.isEmpty() ? Optional.empty() : Optional.of(faces.get(random.nextInt(faces.size())));
    }

    /**
     * The home's rock it digs in, its lining (none: the home's own stone), the gem its nests hold, the hollow's radius,
     * how many nests, how much ground must lie over it, and the roster gem whose crystalback lives in it (none: no
     * critter; a gem with no row in {@link GemCritterHomes} gets none either).
     */
    public record Config(TagKey<Block> in, Optional<BlockStateProvider> lining, NestFind find, IntProvider radius,
                         IntProvider nests, int cover, Optional<String> critter) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.hashedCodec(Registries.BLOCK).fieldOf("in").forGetter(Config::in),
                BlockStateProvider.CODEC.optionalFieldOf("lining").forGetter(Config::lining),
                NestFind.CODEC.fieldOf("nest").forGetter(Config::find),
                IntProvider.codec(1, 4).fieldOf("radius").forGetter(Config::radius),
                IntProvider.codec(1, 8).fieldOf("nests").forGetter(Config::nests),
                Codec.intRange(0, 32).optionalFieldOf("cover", 8).forGetter(Config::cover),
                Codec.STRING.optionalFieldOf("critter").forGetter(Config::critter)
        ).apply(i, Config::new));
    }
}
