package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The End kind of the rebuilt vanilla structures (#157, #3431).
 * <ul>
 *   <li>{@link #mooringSpire}, for the End city: a purpur spire of four floors on an end-stone footing, shulkers on its
 *   walls, and at its top a gangway out to a moored ship. The ship's stern holds the elytra chest: Lootr's
 *   {@code lootr:chests/elytra} table, which the progression pack makes pay a wing membrane (#936). A dragon's head
 *   stands at the prow.</li>
 * </ul>
 * It keeps vanilla's {@code end_city_treasure} table, which the progression pack remaps per act. No traps. Local
 * frame: origin on the ground at the spire's middle; the door faces +z, the ship rides off +x.
 */
final class EndBuilders {
    /** Lootr's elytra chest table, in place of the ship's item frame (#936). */
    private static final ResourceKey<LootTable> ELYTRA =
            ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("lootr", "chests/elytra"));
    /** Floors, and the height of each. */
    private static final int FLOORS = 4, STOREY = 7;
    /** The deck's height: the top floor's. */
    private static final int DECK = FLOORS * STOREY;

    private EndBuilders() {
    }

    static void mooringSpire(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState purpur = Blocks.PURPUR_BLOCK.defaultBlockState();
        BlockState pillar = Blocks.PURPUR_PILLAR.defaultBlockState();
        BlockState bricks = Blocks.END_STONE_BRICKS.defaultBlockState();
        BlockState glass = Blocks.MAGENTA_STAINED_GLASS.defaultBlockState();
        BlockState rod = Blocks.END_ROD.defaultBlockState();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        // 1. The footing, and the spire's shell: pillars at the corners, a window in each wall of each floor.
        Ruin.floor(pl, -6, -6, 6, 6, -1, bricks, Blocks.END_STONE.defaultBlockState(), 12);
        for (int y = 0; y <= DECK; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    int r = Math.max(Math.abs(x), Math.abs(z));
                    if (r < 4) {
                        Ruin.clear(pl, x, y, z, x, y, z);
                        continue;
                    }
                    boolean corner = Math.abs(x) == 4 && Math.abs(z) == 4;
                    int up = y % STOREY;
                    boolean window = !corner && (x == 0 || z == 0) && (up == 3 || up == 4) && y < DECK;
                    pl.set(x, y, z, corner ? pillar : window ? glass : y % STOREY == 0 ? bricks : purpur);
                }
            }
        }
        // 2. The floors, a ladder up the north wall through each, and the door south.
        for (int f = 1; f <= FLOORS; f++) {
            Ruin.fill(pl, -3, f * STOREY, -3, 3, f * STOREY, 3, f == FLOORS ? bricks : purpur);
            Ruin.clear(pl, 0, f * STOREY, -3, 0, f * STOREY, -3);
        }
        for (int y = 0; y <= DECK; y++) {
            pl.set(0, y, -3, ladder);
        }
        Ruin.clear(pl, 0, 0, 4, 0, 1, 4);
        // 3. Each floor: an end rod overhead, a chest, a shulker on the wall.
        for (int f = 0; f < FLOORS; f++) {
            int y = f * STOREY + (f == 0 ? 0 : 1);
            pl.set(2, f * STOREY + STOREY - 1, 2, rod.setValue(net.minecraft.world.level.block.EndRodBlock.FACING, Direction.DOWN));
            if (f > 0) {
                pl.loot(f % 2 == 0 ? -3 : 3, y, 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,
                        pl.turn(Direction.NORTH)), BuiltInLootTables.END_CITY_TREASURE, rnd);
            }
            pl.spawn(EntityType.SHULKER, f % 2 == 0 ? 3 : -3, y, -2, rnd);
        }
        // 4. The roof walk: a parapet round the top, open east to the gangway.
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) == 4 && !(x == 4 && Math.abs(z) <= 1)) {
                    pl.set(x, DECK + 1, z, Blocks.PURPUR_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                }
            }
        }
        // 5. The gangway and the ship: a hull three deep, a deck, rails, a mast with its rod, the stern cabin.
        Ruin.fill(pl, 5, DECK, -1, 7, DECK, 1, purpur);
        for (int x = 8; x <= 18; x++) {
            int half = x == 8 || x == 18 ? 1 : x == 9 || x == 17 ? 2 : 3;
            for (int z = -half; z <= half; z++) {
                for (int y = DECK - 2; y <= DECK; y++) {
                    int in = y == DECK ? half : Math.max(0, half - (DECK - y));
                    if (Math.abs(z) <= in) {
                        pl.set(x, y, z, y == DECK ? purpur : Blocks.OBSIDIAN.defaultBlockState());
                    }
                }
                if (Math.abs(z) == half && x > 8) {
                    pl.set(x, DECK + 1, z, Blocks.PURPUR_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                }
            }
        }
        for (int y = DECK + 1; y <= DECK + 7; y++) {
            pl.set(12, y, 0, pillar);
        }
        pl.set(12, DECK + 8, 0, rod);
        // The stern cabin, open toward the mast: the elytra chest inside, one shulker over it.
        Ruin.fill(pl, 15, DECK + 1, -2, 17, DECK + 3, 2, purpur);
        Ruin.clear(pl, 15, DECK + 1, -1, 16, DECK + 2, 1);
        pl.loot(16, DECK + 1, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.WEST)), ELYTRA, rnd);
        pl.spawn(EntityType.SHULKER, 16, DECK + 4, 0, rnd);
        // The prow, toward the spire's side of the ship: a dragon's head on the rail.
        pl.set(8, DECK + 1, -1, Blocks.DRAGON_HEAD.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
        pl.spawn(EntityType.SHULKER, 10, DECK + 1, 0, rnd);
    }
}
