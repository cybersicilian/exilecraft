package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.block.trap.Traps;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The overgrown reliquary (#157, in place of the jungle temple and YUNG's Better Jungle Temples): an Artificer tomb of
 * mossy stone the jungle has taken. Its traps are the pack's own (#1878) and each shows itself before it fires:
 * <ul>
 *   <li>the entry passage: plates across its floor, a dart trap in each wall beside them (their faces in the wall, and
 *   the skull of the last one to try it on the plates, are the tell);</li>
 *   <li>the lever puzzle: three levers on the floor before the back wall, the order's mark over the true one. The true
 *   lever opens an iron hatch beside it over the stair to the vault; a false one wakes a dart trap set face-up in the
 *   floor beside it (its face shows in the floor).</li>
 * </ul>
 * The vault below holds two chests on the jungle temple's table. Local frame: origin on the ground at the centre; the
 * door faces +z.
 */
final class OvergrownReliquaryBuilder {
    private OvergrownReliquaryBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        // 1. The shell: two storeys of mossy brick, 15 square, a stepped roof, the jungle over it.
        Ruin.floor(pl, -7, -7, 7, 7, -1, Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 8);
        for (int y = 0; y <= 6; y++) {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 7) {
                        pl.set(x, y, z, brick(rnd));
                    }
                }
            }
        }
        Ruin.fill(pl, -7, 7, -7, 7, 7, 7, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        Ruin.fill(pl, -5, 8, -5, 5, 8, 5, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        Ruin.fill(pl, -3, 9, -3, 3, 9, 3, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        Ruin.fill(pl, -1, 10, -1, 1, 10, 1, Ruin::verdigris, rnd);
        for (int i = 0; i < 40; i++) {
            int x = rnd.nextInt(15) - 7;
            int z = rnd.nextInt(15) - 7;
            int top = Math.max(Math.abs(x), Math.abs(z)) <= 1 ? 11 : Math.max(Math.abs(x), Math.abs(z)) <= 3 ? 10
                    : Math.max(Math.abs(x), Math.abs(z)) <= 5 ? 9 : 8;
            pl.set(x, top, z, Blocks.JUNGLE_LEAVES.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        }
        // 2. The hall inside, and the entry passage from the door.
        Ruin.clear(pl, -6, 0, -6, 6, 6, 3);
        Ruin.fill(pl, -6, 0, 4, 6, 6, 6, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        Ruin.clear(pl, -1, 0, 4, 1, 2, 7);
        for (int x = -1; x <= 1; x++) {
            pl.set(x, 3, 7, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        }
        // The passage's darts: plates across z = 5, a trap in each wall at x = +-2, a skull on the plates.
        for (int x = -1; x <= 1; x++) {
            pl.set(x, -1, 5, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
            pl.set(x, 0, 5, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        }
        for (int x = -2; x <= 2; x += 4) {
            dart(pl, x, 0, 5, pl.turn(x < 0 ? Direction.EAST : Direction.WEST));
            pl.set(x, 1, 4, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
        }
        pl.set(0, 0, 6, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        // Pillars and light in the hall.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                Ruin.fill(pl, 4 * sx, 0, 4 * sz - 1, 4 * sx, 5, 4 * sz - 1, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            }
        }
        pl.set(0, 6, -1, Blocks.SOUL_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        Ruin.fill(pl, -1, 7, -2, 1, 7, 0, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());

        // 3. The lever puzzle before the back wall (z = -6): levers at x = -3, 1, 3 on the floor row z = -4; the order's
        // mark over the true one (x = 1). The hatch at x = 0 opens from the true lever's powered floor block beside it.
        for (int x = -3; x <= 3; x++) {
            pl.set(x, -1, -4, Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int x : new int[] {-3, 1, 3}) {
            pl.set(x, 0, -4, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                    .setValue(LeverBlock.FACING, pl.turn(Direction.SOUTH)));
            if (x != 1) {
                // A false lever's floor block is beside a dart trap set in the floor where its puller stands, facing up.
                pl.set(x, -1, -3, Traps.DART_TRAP.get().defaultBlockState().setValue(DispenserBlock.FACING, Direction.UP));
                load(pl, x, -1, -3);
            }
        }
        pl.set(1, 2, -7, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        pl.set(1, 3, -6, Ruin.verdigris(rnd));
        pl.set(0, -1, -4, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.FACING, pl.turn(Direction.SOUTH)));

        // 4. The vault: a ladder down from the hatch, a room under the hall, two chests.
        Ruin.fill(pl, -4, -9, -7, 4, -2, -1, Blocks.STONE_BRICKS.defaultBlockState());
        Ruin.clear(pl, 0, -8, -4, 0, -2, -4);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int y = -8; y <= -2; y++) {
            pl.set(0, y, -4, ladder);
            pl.set(0, y, -5, Blocks.STONE_BRICKS.defaultBlockState());
        }
        Ruin.clear(pl, -3, -8, -3, 3, -5, -2);
        Ruin.clear(pl, -3, -8, -6, -1, -5, -4);
        Ruin.clear(pl, 1, -8, -6, 3, -5, -4);
        for (int x = -2; x <= 2; x += 4) {
            pl.loot(x, -8, -6, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                    BuiltInLootTables.JUNGLE_TEMPLE, rnd);
        }
        pl.set(0, -8, -2, Blocks.SOUL_LANTERN.defaultBlockState());
    }

    private static void dart(Placer pl, int x, int y, int z, Direction facing) {
        pl.set(x, y, z, Traps.DART_TRAP.get().defaultBlockState().setValue(DispenserBlock.FACING, facing));
        load(pl, x, y, z);
    }

    /** Arrows in a dart trap, as the jungle temple's dispensers held. */
    private static void load(Placer pl, int x, int y, int z) {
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

    private static BlockState brick(RandomSource rnd) {
        float f = rnd.nextFloat();
        return f < 0.5f ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : f < 0.8f ? Blocks.STONE_BRICKS.defaultBlockState()
                : f < 0.92f ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    }
}
