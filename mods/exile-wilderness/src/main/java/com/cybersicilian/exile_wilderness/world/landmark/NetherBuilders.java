package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.block.trap.Traps;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The Nether kinds of the rebuilt vanilla structures (#157, #3431), sited on the floor under the roof by their structure's
 * {@code floor_scan}. The fortress waits: it holds the Wither's altar, the bosses thread's (#2293).
 * <ul>
 *   <li>{@link #gildedHold}, for the bastion remnant: a Hollowed hold of blackstone shot with gold, a rampart round a
 *   keep, piglins and their brutes, a hoglin pen, and the hoard in the keep behind a dart run whose faces show.</li>
 * </ul>
 * Each keeps vanilla's bastion tables, which the progression pack remaps per act. Local frame: origin on the floor at
 * the middle; the gate faces +z.
 */
final class NetherBuilders {
    private NetherBuilders() {
    }

    static void gildedHold(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        // 1. The yard on its footing, the rampart with its merlons, the gate south.
        Ruin.floor(pl, -12, -12, 12, 12, -1, bricks, Blocks.BLACKSTONE.defaultBlockState(), 12);
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                int r = Math.max(Math.abs(x), Math.abs(z));
                if (r == 12) {
                    for (int y = 0; y <= 5; y++) {
                        pl.set(x, y, z, stone(rnd));
                    }
                    if ((x + z) % 2 == 0) {
                        pl.set(x, 6, z, Blocks.BLACKSTONE.defaultBlockState());
                    }
                } else {
                    Ruin.clear(pl, x, 0, z, x, 5, z);
                }
            }
        }
        Ruin.clear(pl, -2, 0, 12, 2, 3, 12);
        for (int x = -2; x <= 2; x++) {
            pl.set(x, 4, 12, Blocks.GILDED_BLACKSTONE.defaultBlockState());
        }
        // 2. The keep: nine high, a door south, roofed.
        for (int y = 0; y <= 8; y++) {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 5) {
                        pl.set(x, y, z, stone(rnd));
                    }
                }
            }
        }
        Ruin.clear(pl, -4, 6, -4, 4, 8, 4);
        Ruin.fill(pl, -5, 9, -5, 5, 9, 5, bricks);
        Ruin.clear(pl, 0, 0, 5, 0, 1, 5);
        pl.set(0, 7, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        Ruin.fill(pl, 0, 8, 0, 0, 8, 0, Blocks.CHAIN.defaultBlockState());
        // 3. The hoard: gold at the keep's back corners, the treasure chest, and the dart run before it. Plates across
        // z = -2, a dart trap at each end facing in (their faces show), a skull on the plates.
        for (int x = -4; x <= 4; x += 8) {
            pl.set(x, 0, -4, Blocks.GOLD_BLOCK.defaultBlockState());
            pl.set(x, 1, -4, Blocks.GILDED_BLACKSTONE.defaultBlockState());
        }
        pl.loot(0, 0, -4, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.BASTION_TREASURE, rnd);
        for (int x = -1; x <= 1; x++) {
            pl.set(x, 0, -2, Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE.defaultBlockState());
        }
        dart(pl, -2, 0, -2, pl.turn(Direction.EAST));
        dart(pl, 2, 0, -2, pl.turn(Direction.WEST));
        pl.set(1, 0, -1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        // 4. The hoglin pen in the north-east yard, its chest beside it; the gate's and the yard's chests.
        for (int x = 6; x <= 10; x++) {
            for (int z = -10; z <= -6; z++) {
                if (x == 6 || x == 10 || z == -10 || z == -6) {
                    pl.set(x, 0, z, Blocks.NETHER_BRICK_FENCE.defaultBlockState());
                }
            }
        }
        pl.set(8, -1, -8, Blocks.CRIMSON_NYLIUM.defaultBlockState());
        pl.loot(8, 0, -5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.BASTION_HOGLIN_STABLE, rnd);
        pl.loot(-3, 0, 10, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.EAST)),
                BuiltInLootTables.BASTION_BRIDGE, rnd);
        pl.loot(-10, 0, -10, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.BASTION_OTHER, rnd);
        pl.loot(10, 0, 9, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.WEST)),
                BuiltInLootTables.BASTION_OTHER, rnd);
        // 5. Its holders.
        pl.spawn(EntityType.HOGLIN, 8, 0, -8, rnd);
        pl.spawn(EntityType.HOGLIN, 7, 0, -7, rnd);
        pl.spawn(EntityType.PIGLIN, -8, 0, 4, rnd);
        pl.spawn(EntityType.PIGLIN, 8, 0, 4, rnd);
        pl.spawn(EntityType.PIGLIN, -6, 0, -8, rnd);
        pl.spawn(EntityType.PIGLIN_BRUTE, -3, 0, 2, rnd);
        pl.spawn(EntityType.PIGLIN_BRUTE, 3, 0, 2, rnd);
    }

    private static BlockState stone(RandomSource rnd) {
        float f = rnd.nextFloat();
        return f < 0.6f ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : f < 0.85f
                ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : f < 0.96f
                ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.GILDED_BLACKSTONE.defaultBlockState();
    }

    /** A dart trap loaded with arrows. */
    private static void dart(Placer pl, int x, int y, int z, Direction facing) {
        pl.set(x, y, z, Traps.DART_TRAP.get().defaultBlockState().setValue(DispenserBlock.FACING, facing));
        ListTag items = new ListTag();
        for (int slot = 0; slot < 2; slot++) {
            CompoundTag stack = new CompoundTag();
            stack.putByte("Slot", (byte) slot);
            stack.putString("id", "minecraft:arrow");
            stack.putInt("count", 16);
            items.add(stack);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        pl.data(x, y, z, tag);
    }
}
