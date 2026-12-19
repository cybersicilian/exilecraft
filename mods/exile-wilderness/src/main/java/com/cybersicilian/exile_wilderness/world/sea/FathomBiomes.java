package com.cybersicilian.exile_wilderness.world.sea;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * The Fathom's biomes ({@code exile_wilderness:fathom_zones}): each column's zone from its sea floor ({@link Zones}),
 * so the plain and the trench each carry their own floor life, creatures and places, and the water over them is the
 * midnight water. A column is read once and kept: the floor costs a few noise samples, and a chunk asks for the same
 * column at every height.
 */
public final class FathomBiomes extends BiomeSource {
    public static final MapCodec<FathomBiomes> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("midnight").forGetter(s -> s.midnight),
            Biome.CODEC.fieldOf("plain").forGetter(s -> s.plain),
            Biome.CODEC.fieldOf("trench").forGetter(s -> s.trench)
    ).apply(i, FathomBiomes::new));

    private static final int SLOTS = 1024;

    /** The columns a thread read last: quart x and z packed as the key, then the share and the floor. */
    private static final class Columns {
        final long[] key = new long[SLOTS];
        final double[] share = new double[SLOTS];
        final double[] floor = new double[SLOTS];
        long world = Long.MIN_VALUE;

        Columns() {
            java.util.Arrays.fill(key, Long.MIN_VALUE);
        }
    }

    private static final ThreadLocal<Columns> COLUMNS = ThreadLocal.withInitial(Columns::new);

    private final Holder<Biome> midnight;
    private final Holder<Biome> plain;
    private final Holder<Biome> trench;

    public FathomBiomes(Holder<Biome> midnight, Holder<Biome> plain, Holder<Biome> trench) {
        this.midnight = midnight;
        this.plain = plain;
        this.trench = trench;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(midnight, plain, trench);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        if (!SeaDeeps.fathomOpen()) {
            return midnight;
        }
        Columns c = COLUMNS.get();
        long world = SeaDeeps.wiring();
        if (c.world != world) { // another world, or the wiring was laid again: what was read is stale
            java.util.Arrays.fill(c.key, Long.MIN_VALUE);
            c.world = world;
        }
        long key = ((long) qx << 32) ^ (qz & 0xFFFFFFFFL);
        int slot = (int) ((key * 0x9E3779B97F4A7C15L) >>> 54);
        if (c.key[slot] != key) {
            int x = QuartPos.toBlock(qx) + 2;
            int z = QuartPos.toBlock(qz) + 2;
            c.share[slot] = SeaDeeps.share(x, z);
            c.floor[slot] = c.share[slot] < Zones.OPEN ? Double.NaN : SeaDeeps.fathomFloor(x, z);
            c.key[slot] = key;
        }
        return switch (Zones.at(c.share[slot], c.floor[slot], QuartPos.toBlock(qy))) {
            case MIDNIGHT -> midnight;
            case PLAIN -> plain;
            case TRENCH -> trench;
        };
    }
}
