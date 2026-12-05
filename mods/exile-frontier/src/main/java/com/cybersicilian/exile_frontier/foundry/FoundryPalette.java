package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Sunken Foundry's materials, as weighted mixes so no wall reads as one flat block. Picks are a hash of the
 * position, so the same world always builds the same Foundry.
 *
 * <p>The look follows the pack's style: dark worked stone, copper that greens the deeper you go, brass where
 * Create is installed, warm forge light above and Resonance blue-white light at the Descent.
 */
final class FoundryPalette {
    /** A weighted mix of block states. */
    static final class Mix {
        private final List<BlockState> states = new ArrayList<>();

        Mix add(Block block, int weight) {
            for (int i = 0; i < weight; i++) {
                states.add(block.defaultBlockState());
            }
            return this;
        }

        BlockState pick(long seed, int x, int y, int z) {
            return states.get(Math.floorMod(hash(seed, x, y, z), states.size()));
        }
    }

    static long hash(long seed, int x, int y, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return h;
    }

    /** Foundry stone (deepslate look), clean-cut. */
    static final Mix DEEPSLATE_WALL = new Mix()
            .add(FrontierRegistries.FOUNDRY_BRICKS.get(), 10).add(FrontierRegistries.CRACKED_FOUNDRY_BRICKS.get(), 4)
            .add(FrontierRegistries.FOUNDRY_TILES.get(), 3).add(FrontierRegistries.CRACKED_FOUNDRY_TILES.get(), 1)
            .add(FrontierRegistries.POLISHED_FOUNDRY_STONE.get(), 2);
    /** Forge stone (blackstone look): the Keeper's Hall and the deep labyrinth. */
    static final Mix BLACKSTONE_WALL = new Mix()
            .add(FrontierRegistries.FORGE_BRICKS.get(), 10).add(FrontierRegistries.CRACKED_FORGE_BRICKS.get(), 4)
            .add(FrontierRegistries.FORGE_STONE.get(), 3);
    /** Old Foundry stone for the prison levels (the stair, the Archive, the first maze layer): cracked and damp. */
    static final Mix CRYPT_WALL = new Mix()
            .add(FrontierRegistries.FOUNDRY_BRICKS.get(), 9).add(FrontierRegistries.CRACKED_FOUNDRY_BRICKS.get(), 5)
            .add(FrontierRegistries.MOSSY_FOUNDRY_BRICKS.get(), 3).add(FrontierRegistries.FOUNDRY_TILES.get(), 2)
            .add(FrontierRegistries.COBBLED_FOUNDRY_STONE.get(), 1);
    /** The same stone just under the surface, where the wet gets in: more moss. */
    static final Mix DAMP_WALL = new Mix()
            .add(FrontierRegistries.MOSSY_FOUNDRY_BRICKS.get(), 6).add(FrontierRegistries.FOUNDRY_BRICKS.get(), 5)
            .add(FrontierRegistries.CRACKED_FOUNDRY_BRICKS.get(), 4).add(FrontierRegistries.COBBLED_FOUNDRY_STONE.get(), 2);
    /** Worn floor flags: polished and tiled, broken in places. */
    static final Mix CRYPT_FLOOR = new Mix()
            .add(FrontierRegistries.POLISHED_FOUNDRY_STONE.get(), 4).add(FrontierRegistries.FOUNDRY_TILES.get(), 4)
            .add(FrontierRegistries.CRACKED_FOUNDRY_TILES.get(), 3).add(FrontierRegistries.COBBLED_FOUNDRY_STONE.get(), 1);
    /** The Wake Hall is vanilla stone, so it can be worked: an old barrow of brick gone green and cracked. */
    static final Mix BARROW_WALL = new Mix()
            .add(Blocks.STONE_BRICKS, 6).add(Blocks.CRACKED_STONE_BRICKS, 4).add(Blocks.MOSSY_STONE_BRICKS, 4)
            .add(Blocks.MOSSY_COBBLESTONE, 1).add(Blocks.TUFF_BRICKS, 1);
    static final Mix BARROW_FLOOR = new Mix()
            .add(Blocks.DEEPSLATE_TILES, 4).add(Blocks.CRACKED_DEEPSLATE_TILES, 3).add(Blocks.POLISHED_DEEPSLATE, 3)
            .add(Blocks.DEEPSLATE_BRICKS, 2).add(Blocks.COBBLED_DEEPSLATE, 1);
    /** The worn ground round the barrow's walls. */
    static final Mix APRON = new Mix()
            .add(Blocks.MOSSY_COBBLESTONE, 3).add(Blocks.COBBLESTONE, 2).add(Blocks.COARSE_DIRT, 2)
            .add(Blocks.MOSS_BLOCK, 1).add(Blocks.GRAVEL, 1);
    static final Mix RUBBLE = new Mix()
            .add(Blocks.COBBLED_DEEPSLATE, 4).add(Blocks.TUFF, 2).add(Blocks.GRAVEL, 1);
    /** The Wake Road's paving: the order's old cobbles, mossed over and worn through to stone and gravel. */
    static final Mix ROAD = new Mix()
            .add(Blocks.COBBLESTONE, 4).add(Blocks.MOSSY_COBBLESTONE, 3).add(Blocks.STONE, 1).add(Blocks.GRAVEL, 1);
    /** The stairs its cart ramps are cut from, where it climbs or falls a block (exile_ramps: a ramp's material). */
    static final Mix ROAD_RAMP = new Mix()
            .add(Blocks.COBBLESTONE_STAIRS, 4).add(Blocks.MOSSY_COBBLESTONE_STAIRS, 3).add(Blocks.STONE_STAIRS, 1);

    /** Copper trim that has aged more the deeper it sits: 0 is the surface, 1 the Descent. */
    static Block copperTrim(double depth) {
        if (depth < 0.25) {
            return Blocks.WAXED_CUT_COPPER;
        }
        if (depth < 0.5) {
            return Blocks.WAXED_EXPOSED_CUT_COPPER;
        }
        if (depth < 0.8) {
            return Blocks.WAXED_WEATHERED_CUT_COPPER;
        }
        return Blocks.WAXED_OXIDIZED_CUT_COPPER;
    }

    static Block copperGrate(double depth) {
        if (depth < 0.25) {
            return Blocks.WAXED_COPPER_GRATE;
        }
        if (depth < 0.5) {
            return Blocks.WAXED_EXPOSED_COPPER_GRATE;
        }
        if (depth < 0.8) {
            return Blocks.WAXED_WEATHERED_COPPER_GRATE;
        }
        return Blocks.WAXED_OXIDIZED_COPPER_GRATE;
    }

    /**
     * A Foundry stone shape by id, such as {@code foundry_brick_stairs} or {@code polished_foundry_stone_wall}
     * ({@code FrontierRegistries.foundryShapes}). They are Foundry stone too, so steps and cornices are as hard as
     * the walls.
     */
    static Block shape(String id) {
        return BuiltInRegistries.BLOCK.get(ExileFrontier.id(id));
    }

    /** Create's brass casing when Create is installed (the pack's brass), else waxed cut copper. */
    static Block brass() {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", "brass_casing"))
                .orElse(Blocks.WAXED_CUT_COPPER);
    }

    private FoundryPalette() {
    }
}
