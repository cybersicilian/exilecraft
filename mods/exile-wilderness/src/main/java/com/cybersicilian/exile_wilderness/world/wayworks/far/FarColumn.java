package com.cybersicilian.exile_wilderness.world.wayworks.far;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One far column, as seen from a long way off: solid {@code ground} up to (not including) {@code groundTop}, topped by
 * {@code top}, with {@code fluid} standing from there up to {@code fluidTop} when it is higher. Read from the seed, with
 * no chunk generated ({@link FarTerrain}).
 */
public record FarColumn(int groundTop, BlockState top, BlockState ground, int fluidTop, BlockState fluid,
                        Holder<Biome> biome, int canopy, BlockState leaves) {
    public boolean wet() {
        return fluidTop > groundTop;
    }
}
