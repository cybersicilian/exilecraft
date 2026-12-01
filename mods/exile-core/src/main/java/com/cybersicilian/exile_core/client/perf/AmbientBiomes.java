package com.cybersicilian.exile_core.client.perf;

import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Whether vanilla's ambient-particle roll at a block can find a biome that has ambient particles (the Nether's ash and
 * spores, some modded biomes). {@code ClientLevel.doAnimateTick} looks up the zoomed biome of each of its ~1,300 random
 * blocks a tick only to ask that, and the zoomed lookup hashes eight cell distances: about 6% of the render thread in
 * the 30 Nov smoothness run, for an answer that is "none" everywhere in the overworld's usual biomes.
 *
 * <p>The zoomed lookup of {@code pos} reads one of the 2x2x2 noise cells starting at quart {@code (pos - 2) >> 2}
 * ({@code BiomeManager.getBiome}), each from its chunk's section as {@code ChunkAccess.getNoiseBiome} clamps it. When the
 * biome palettes of every chunk section those cells fall in hold no biome with ambient particles, whatever cell the
 * lookup picks has none either, so the answer is known without it. Unsure (a chunk not loaded) counts as not quiet.
 */
public final class AmbientBiomes {
    private static final Predicate<Holder<Biome>> AMBIENT = h -> h.value().getAmbientParticle().isPresent();

    private AmbientBiomes() {}

    /** True when no biome vanilla's zoomed lookup could return at {@code pos} has ambient particles. */
    public static boolean quiet(ClientLevel level, BlockPos pos) {
        int qx = QuartPos.fromBlock(pos.getX() - 2), qy = QuartPos.fromBlock(pos.getY() - 2), qz = QuartPos.fromBlock(pos.getZ() - 2);
        int minQ = QuartPos.fromBlock(level.getMinBuildHeight());
        int maxQ = minQ + QuartPos.fromBlock(level.getHeight()) - 1;
        int lowSection = level.getSectionIndex(QuartPos.toBlock(Mth.clamp(qy, minQ, maxQ)));
        int highSection = level.getSectionIndex(QuartPos.toBlock(Mth.clamp(qy + 1, minQ, maxQ)));
        int cx0 = QuartPos.toSection(qx), cx1 = QuartPos.toSection(qx + 1);
        int cz0 = QuartPos.toSection(qz), cz1 = QuartPos.toSection(qz + 1);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) return false;
                LevelChunkSection[] sections = chunk.getSections();
                for (int s = lowSection; s <= highSection; s++) {
                    if (s < 0 || s >= sections.length || sections[s].getBiomes().maybeHas(AMBIENT)) return false;
                }
            }
        }
        return true;
    }

    /** Whether {@code biome} has no ambient particles, so it can stand in for a quiet lookup's answer. */
    public static boolean silent(Holder<Biome> biome) {
        return !AMBIENT.test(biome);
    }
}
