package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A fresh Starfall crater comes down (#2534): the one crater structure, {@code exile_frontier:starfall_crater} (AE2's
 * meteorite under our placement, #2490 M16), placed on loaded ground the way {@code /place structure} does it, so
 * Exile Core's {@code StarfallCoreMixin} swaps its quartz core for the Starfall core as it does in world generation.
 * The craters world generation stands are the old ones from the first Starfall; this is the fresh one the story asks
 * for after the Tolling Ring falls (docs/worldgen.md § Placement tells the story). Worldgen can't read a world flag at
 * chunk time, so the fresh crater is placed live instead of a second placement. Nothing else places meteorites: AE2's
 * own placement is off ({@code #ae2:has_meteorites} is empty).
 *
 * <p>Vanilla calls only, so Exile Frontier needs no AE2 on its classpath; without AE2 the structure isn't loaded (its
 * JSON is {@code mod_loaded}-conditioned) and nothing falls.
 */
public final class StarfallLanding {
    /** The Starfall crater structure (the Eclipse leader reads which crater it stands in, #1166). */
    public static final ResourceKey<Structure> CRATER = ResourceKey.create(Registries.STRUCTURE,
            ExileFrontier.id("starfall_crater"));
    /** How far from the party it comes down: within reach, clear of where they stand. */
    private static final int NEAR = 56;
    private static final int FAR = 96;
    /** Places tried: AE2 turns down about half of the chunks it is offered (its large-feature coin). */
    private static final int TRIES = 24;

    private StarfallLanding() {
    }

    /**
     * Brings a fresh crater down in reach of {@code near}, in the overworld; if {@code level} is another dimension, near
     * an overworld player instead, or not at all with none there. Returns whether one came down.
     */
    public static boolean fall(ServerLevel level, Vec3 near) {
        return fall(level, near, Float.NaN);
    }

    /**
     * As {@link #fall(ServerLevel, Vec3)}, the crater landing the way {@code bearing} points (radians from +x toward +z,
     * the Tolling Ring's stars, #2592), give or take a quarter turn's tenth; any way at all when it is NaN.
     */
    public static boolean fall(ServerLevel level, Vec3 near, float bearing) {
        ServerLevel overworld = level.getServer().overworld();
        Vec3 at = near;
        if (level != overworld) {
            @Nullable ServerPlayer someone = overworld.players().isEmpty() ? null : overworld.players().get(0);
            if (someone == null) return false;
            at = someone.position();
        }
        @Nullable Structure crater = overworld.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CRATER);
        if (crater == null) return false; // no AE2: no craters at all
        RandomSource random = overworld.getRandom();
        // First pass: only ground already loaded round the party; second pass loads what it needs.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < TRIES; i++) {
                double angle = Float.isNaN(bearing) ? random.nextDouble() * Mth.TWO_PI
                        : bearing + random.nextGaussian() * 0.15 * (1 + pass + i / 8); // wider as tries fail
                double dist = Mth.nextDouble(random, NEAR, FAR);
                ChunkPos chunk = new ChunkPos(SectionPos.blockToSectionCoord(at.x + Math.cos(angle) * dist),
                        SectionPos.blockToSectionCoord(at.z + Math.sin(angle) * dist));
                StructureStart start = start(overworld, crater, chunk, random.nextLong());
                if (!start.isValid()) continue;
                if (pass == 0 && !loaded(overworld, start.getBoundingBox())) continue;
                place(overworld, start);
                return true;
            }
        }
        ExileFrontier.LOG.warn("Starfall: no fresh crater could come down near {}", at);
        return false;
    }

    /**
     * Places a Starfall crater structure centered near {@code at}, if AE2's crater structure is loaded. Used by
     * {@code /exile starwake crater} (#2288). Returns the placed structure’s surface centre, or null if none was placed.
     */
    public static @Nullable net.minecraft.core.BlockPos placeAt(ServerLevel level, net.minecraft.core.BlockPos at) {
        @Nullable Structure crater = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CRATER);
        if (crater == null) return null;
        ChunkPos chunk = new ChunkPos(at);
        RandomSource random = level.getRandom();
        for (int i = 0; i < TRIES; i++) {
            StructureStart start = start(level, crater, chunk, random.nextLong());
            if (!start.isValid()) continue;
            place(level, start, false);
            var center = start.getBoundingBox().getCenter();
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, center.getX(), center.getZ());
            return new net.minecraft.core.BlockPos(center.getX(), y, center.getZ());
        }
        return null;
    }

    /** The crater's start in {@code chunk}, from a seed of its own so it is a new crater, not a worldgen one. */
    private static StructureStart start(ServerLevel level, Structure crater, ChunkPos chunk, long seed) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return crater.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), seed, chunk, 0, level, biome -> true);
    }

    private static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= SectionPos.blockToSectionCoord(box.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= SectionPos.blockToSectionCoord(box.maxZ()); z++) {
                if (!level.hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    /** As {@code PlaceCommand.placeStructure}: every chunk under its box, then the landing heard far off. */
    private static void place(ServerLevel level, StructureStart start) {
        place(level, start, com.cybersicilian.exile_frontier.dissonance.SourSpread.sealBroken(level));
    }

    private static void place(ServerLevel level, StructureStart start, boolean seedStarwake) {
        BoundingBox box = start.getBoundingBox();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        ChunkPos from = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ()));
        ChunkPos to = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
        ChunkPos.rangeClosed(from, to).forEach(c -> {
            level.getChunk(c.x, c.z); // loads it if the first pass found nothing loaded
            start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                    new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(),
                            c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c);
        });
        double x = box.getCenter().getX() + 0.5;
        double z = box.getCenter().getZ() + 0.5;
        double y = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) x, (int) z);
        if (seedStarwake) {
            com.cybersicilian.exile_frontier.starwake.StarwakeCrater.seed(level,
                    new net.minecraft.core.BlockPos((int) x, (int) y, (int) z),
                    com.cybersicilian.exile_frontier.starwake.StarwakeCrater.DEFAULT_RADIUS);
        }
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 16.0F, 0.5F);
        level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 16.0F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 1.0, z, 3, 3.0, 1.0, 3.0, 0.0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 1.0, z, 60, 4.0, 2.0, 4.0, 0.02);
    }
}
