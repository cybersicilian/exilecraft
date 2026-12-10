package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The hedge hut (replaces vanilla's swamp hut): a hedge alchemist's stilt house standing in the shallows, mangrove
 * roots trailing from the deck, a cauldron over a cold fire, pots of mushrooms and her notes on the cauldron map.
 * A witch still keeps it (the structure's spawn override).
 *
 * <p>Local frame: origin on the water's surface (or the ground) at the hut's centre; deck at y 2; the door and the
 * porch toward +z.
 */
final class HedgeHutBuilder {
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/hedge_hut"));
    static final int DECK = 2;
    static final ResourceLocation STYLE = DecorStyles.RUSTIC;

    private HedgeHutBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState post = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        BlockState stilt = Blocks.MANGROVE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);

        BlockState roof = pl.decor(STYLE, "roof", null, rnd, Blocks.SPRUCE_STAIRS.defaultBlockState());

        Ruin.clear(pl, -4, DECK, -4, 4, DECK + 8, 6);

        // Stilts under the corners and the porch, down through the water to the mud.
        int[][] stilts = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}, {-2, 5}, {2, 5}};
        for (int[] s : stilts) {
            Ruin.post(pl, s[0], DECK - 1, s[1], stilt, 14);
        }
        // The deck and the porch; one porch board has rotted through.
        int rotten = rnd.nextInt(5) - 2;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 5; z++) {
                if (z > 3 && Math.abs(x) > 2) {
                    continue;
                }
                if (z == 5 && x == rotten) {
                    continue;
                }
                pl.set(x, DECK, z, planks);
            }
        }
        // Roots trail from the deck's edge.
        for (int i = 0; i < 7; i++) {
            int x = rnd.nextInt(7) - 3;
            int z = rnd.nextBoolean() ? -3 : 3;
            pl.set(x, DECK - 1, z, rnd.nextBoolean() ? Blocks.MANGROVE_ROOTS.defaultBlockState() : Blocks.HANGING_ROOTS.defaultBlockState());
        }

        // Walls: plank panels between dark corner posts, a doorway toward the porch, a window on each side.
        for (int y = DECK + 1; y <= DECK + 3; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean edgeX = Math.abs(x) == 3;
                    boolean edgeZ = Math.abs(z) == 3;
                    if (!edgeX && !edgeZ) {
                        continue;
                    }
                    if (edgeX && edgeZ) {
                        pl.set(x, y, z, post);
                        continue;
                    }
                    boolean door = z == 3 && x == 0 && y <= DECK + 2;
                    boolean window = y == DECK + 2 && ((edgeX && z == 0) || (z == -3 && x == 0));
                    if (door) {
                        continue;
                    }
                    if (window) {
                        pl.decor(STYLE, "window", x, y, z, edgeX ? (x < 0 ? Direction.WEST : Direction.EAST) : Direction.NORTH, rnd,
                                Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    pl.set(x, y, z, planks);
                }
            }
        }
        // Gable roof, ridge along x, overhanging a block all round; the gable ends filled in.
        for (int z = -4; z <= 4; z++) {
            int y = DECK + 4 + (4 - Math.abs(z)) / 2;
            for (int x = -4; x <= 4; x++) {
                if (z == 0) {
                    pl.decor(STYLE, "roof_ridge", x, y, z, null, rnd, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                } else {
                    pl.set(x, y, z, Ruin.stair(pl, roof, z < 0 ? Direction.SOUTH : Direction.NORTH, false));
                }
            }
            for (int yy = DECK + 4; yy < y; yy++) {
                pl.set(-3, yy, z, planks);
                pl.set(3, yy, z, planks);
            }
        }

        // Inside: the cauldron over a cold fire, pots of what grows here, her notes, a barrel of ingredients.
        pl.set(-2, DECK, -2, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        int level = rnd.nextInt(4);
        pl.set(-2, DECK + 1, -2, level == 0 ? Blocks.CAULDRON.defaultBlockState()
                : Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, level));
        pl.loot(2, DECK + 1, -2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), LOOT, rnd);
        Ruin.lectern(pl, 2, DECK + 1, 1, Direction.WEST, LandmarkLore.hedgeNotes(piece, RandomSource.create(piece.seed)));
        // Her bench is the apothecary's station, so the hut reads as an Apothecary, not a Study (#3198).
        pl.set(-2, DECK + 1, 1, Placer.modBlock("exile_core:alchemy_bench", Blocks.CRAFTING_TABLE));
        pl.decor(STYLE, "chair", -1, DECK + 1, 1, Direction.WEST, rnd, Blocks.SPRUCE_STAIRS.defaultBlockState());
        pl.furnish(STYLE, "shelf", -2, DECK + 3, -1, Direction.EAST, rnd);
        pl.decor(STYLE, "store", 1, DECK + 1, -2, null, rnd, Blocks.BARREL.defaultBlockState());
        pl.decor(STYLE, "pot", 2, DECK + 1, 2, null, rnd, Blocks.DECORATED_POT.defaultBlockState());
        BlockState[] pots = {Blocks.POTTED_RED_MUSHROOM.defaultBlockState(), Blocks.POTTED_BROWN_MUSHROOM.defaultBlockState(),
                Blocks.POTTED_BLUE_ORCHID.defaultBlockState(), Blocks.POTTED_FERN.defaultBlockState(), Blocks.POTTED_DEAD_BUSH.defaultBlockState()};
        pl.set(-2, DECK + 1, 2, pots[rnd.nextInt(pots.length)]);
        pl.set(-1, DECK + 1, -2, pots[rnd.nextInt(pots.length)]);
        pl.decor(STYLE, "lamp_table", 0, DECK + 1, -2, null, rnd,
                Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 1 + rnd.nextInt(4)));
        pl.decor(STYLE, "lamp_hanging", 0, DECK + 4, 0, null, rnd, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        pl.decor(STYLE, "rug", 0, DECK + 1, 0, null, rnd, Blocks.BROWN_CARPET.defaultBlockState());
        Ruin.door(pl, STYLE, 0, DECK + 1, 3, Direction.SOUTH, rnd);
        // Porch rail.
        BlockState fence = pl.decor(STYLE, "rail", null, rnd, Blocks.SPRUCE_FENCE.defaultBlockState());
        pl.set(-2, DECK + 1, 5, Ruin.joined(pl, fence, Direction.NORTH));
        pl.set(-2, DECK + 1, 4, Ruin.joined(pl, fence, Direction.SOUTH));
        pl.set(2, DECK + 1, 5, Ruin.joined(pl, fence, Direction.NORTH));
        pl.set(2, DECK + 1, 4, Ruin.joined(pl, fence, Direction.SOUTH));

        Ruin.weather(pl, rnd, -4, DECK, -4, 4, DECK + 8, 5, 0.09f, 0f, (x, z) -> Math.abs(x) < 3 && Math.abs(z) < 3);
    }
}
