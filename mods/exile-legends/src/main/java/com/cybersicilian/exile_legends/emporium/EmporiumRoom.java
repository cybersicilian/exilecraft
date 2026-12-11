package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/**
 * The shop behind the door: one cramped, cluttered room in {@code exile_legends:emporium}, the same room whichever
 * door it opens behind. Eleven by nine, four high, walled in shelves and sundries, a counter across the back with
 * Rhev Boul behind it, and its own door in the south wall: opening that one takes you back out. Built once, in code.
 */
final class EmporiumRoom {
    private EmporiumRoom() {}

    static final ResourceKey<Level> DIMENSION =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "emporium"));

    static final int W = 5, D = 4, FLOOR = 63, TOP = 68;
    /** The lower half of the shop's own door, in the middle of the south wall. */
    static final BlockPos EXIT = new BlockPos(0, FLOOR + 1, D + 1);
    /** Where a shopper comes in: a step inside the door, facing the counter. */
    static final BlockPos ARRIVE = EXIT.north();
    /** Where Rhev stands: on a crate, behind the counter. */
    static final BlockPos COUNTER_SPOT = new BlockPos(0, FLOOR + 2, -D + 1);
    static final AABB ROOM = new AABB(-W - 1, FLOOR, -D - 1, W + 2, TOP + 1, D + 2);

    static boolean isExit(BlockPos pos) {
        return pos.equals(EXIT) || pos.equals(EXIT.above());
    }

    static boolean inside(ServerLevel level) {
        return level.dimension() == DIMENSION;
    }

    /** Builds the room, once. */
    static void build(ServerLevel level) {
        level.getChunk(0, 0);
        level.getChunk(-1, 0);
        level.getChunk(0, -1);
        level.getChunk(-1, -1);
        for (int x = -W - 1; x <= W + 1; x++) {
            for (int z = -D - 1; z <= D + 1; z++) {
                for (int y = FLOOR; y <= TOP; y++) {
                    boolean wall = Math.abs(x) == W + 1 || Math.abs(z) == D + 1;
                    BlockState st;
                    if (y == FLOOR) st = (x + z & 1) == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
                    else if (y == TOP) st = Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    else if (wall) st = wall(x, y, z);
                    else st = Blocks.AIR.defaultBlockState();
                    level.setBlock(new BlockPos(x, y, z), st, 2);
                }
            }
        }
        // A runner down the middle, a counter across the back.
        for (int z = -D + 3; z < D; z++) level.setBlock(new BlockPos(0, FLOOR + 1, z), Blocks.RED_CARPET.defaultBlockState(), 2);
        for (int x = -W; x <= W; x++) com.cybersicilian.exile_core.world.rewrite.LootHolds.place(level, new BlockPos(x, FLOOR + 1, -D + 2), Blocks.BARREL.defaultBlockState(), 2); // crates, not storage (docs/loot-finds.md)
        // He's short: he stands on a crate behind the counter.
        com.cybersicilian.exile_core.world.rewrite.LootHolds.place(level, COUNTER_SPOT.below(), Blocks.BARREL.defaultBlockState(), 2);
        sundries(level);
        door(level);
    }

    private static BlockState wall(int x, int y, int z) {
        if (z == D + 1 && x == 0 && y <= FLOOR + 2) return Blocks.AIR.defaultBlockState();   // the door's hole
        if ((x * 7 + z * 3 + y) % 5 == 0) return Blocks.CHISELED_BOOKSHELF.defaultBlockState();
        if ((x + y + z) % 4 == 0) return Blocks.BARREL.defaultBlockState();
        if (y == FLOOR + 1) return Blocks.DARK_OAK_PLANKS.defaultBlockState();
        return Blocks.BOOKSHELF.defaultBlockState();
    }

    private static void door(ServerLevel level) {
        BlockState lower = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        level.setBlock(EXIT, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(EXIT.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
    }

    /** The clutter: lanterns hung low, candles on the counter, cobwebs in the corners, odd pots and a cauldron. */
    private static void sundries(ServerLevel level) {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (BlockPos p : List.of(new BlockPos(-3, TOP - 1, -1), new BlockPos(3, TOP - 1, 2), new BlockPos(0, TOP - 1, 1))) {
            level.setBlock(p, lantern, 2);
        }
        BlockState candles = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
        level.setBlock(new BlockPos(-2, FLOOR + 2, -D + 2), candles, 2);
        level.setBlock(new BlockPos(3, FLOOR + 2, -D + 2), Blocks.SKELETON_SKULL.defaultBlockState(), 2);
        for (int[] c : new int[][] {{-W, -D}, {W, -D}, {-W, D}, {W, D}}) {
            level.setBlock(new BlockPos(c[0], TOP - 1, c[1]), Blocks.COBWEB.defaultBlockState(), 2);
        }
        level.setBlock(new BlockPos(-W, FLOOR + 1, 2), com.cybersicilian.exile_core.world.rewrite.StructureRewrites.rewriteOne(Blocks.CAULDRON.defaultBlockState()), 2);   // #2417
        level.setBlock(new BlockPos(W, FLOOR + 1, 1), Blocks.DECORATED_POT.defaultBlockState(), 2);
        level.setBlock(new BlockPos(W, FLOOR + 1, -1), Blocks.POTTED_DEAD_BUSH.defaultBlockState(), 2);
        level.setBlock(new BlockPos(-W, FLOOR + 1, -1), Blocks.LECTERN.defaultBlockState(), 2);
        level.setBlock(new BlockPos(-W, TOP - 1, 0), Blocks.CHAIN.defaultBlockState(), 2);
        level.setBlock(new BlockPos(W, FLOOR + 1, 3), Blocks.JUKEBOX.defaultBlockState(), 2);
        level.setBlock(new BlockPos(-W, FLOOR + 1, 3), Blocks.BELL.defaultBlockState(), 2);
    }

    /** Rhev, behind his counter: the one there, or a new one when the room's entities are loaded and he isn't. */
    static RhevBoulEntity rhev(ServerLevel level) {
        List<RhevBoulEntity> found = level.getEntitiesOfClass(RhevBoulEntity.class, ROOM);
        if (!found.isEmpty()) {
            for (int i = 1; i < found.size(); i++) found.get(i).discard();
            return found.get(0);
        }
        if (!level.areEntitiesLoaded(ChunkPos.asLong(COUNTER_SPOT))) return null;
        RhevBoulEntity rhev = EmporiumInit.RHEV_BOUL.get().create(level);
        if (rhev == null) return null;
        rhev.moveTo(COUNTER_SPOT.getX() + 0.5, COUNTER_SPOT.getY(), COUNTER_SPOT.getZ() + 0.5, 0F, 0F);
        rhev.setYHeadRot(0F);
        rhev.finalizeSpawn(level, level.getCurrentDifficultyAt(COUNTER_SPOT), MobSpawnType.EVENT, null);
        level.addFreshEntity(rhev);
        return rhev;
    }
}
