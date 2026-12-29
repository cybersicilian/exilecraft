package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Husbandry on the wayside: places where someone keeps animals and has only just stepped away. The bees are in
 * their hives and the flock is in its fold, so these are the parts of the world that are still alive. Both feed
 * Exile Core's husbandry later (hives to move, a flock to take on).
 *
 * <p>Local frame: origin on the ground at the centre; the front (gate, shed) faces +z. Walls follow the ground
 * ({@link Placer#groundY}), so a fold on a gentle slope still holds its sheep.
 */
final class HusbandryWayside {
    static final ResourceKey<LootTable> APIARY_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/apiary"));
    static final ResourceKey<LootTable> FOLD_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/sheepfold"));

    private static final int[][] HIVES = {{-4, -2}, {-2, -3}, {0, -4}, {2, -3}, {4, -2}};

    private HusbandryWayside() {
    }

    /** An arc of hives on posts round a cold smoke fire, flowers sown between, and an open shed with the honey. */
    static void apiary(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -5, 0, -5, 5, 4, 4);
        BlockState post = Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState());
        int hives = 3 + rnd.nextInt(3);
        int skip = hives == 5 ? -1 : rnd.nextInt(HIVES.length);
        int placed = 0;
        for (int i = 0; i < HIVES.length && placed < hives; i++) {
            if (i == skip || (hives == 3 && i == (skip + 2) % HIVES.length)) {
                continue;
            }
            int x = HIVES[i][0];
            int z = HIVES[i][1];
            Ruin.post(pl, x, 0, z, post, 4);
            hive(pl, x, 1, z, rnd.nextInt(6), 1 + rnd.nextInt(3), rnd.nextLong());
            placed++;
        }
        // The smoke fire beekeepers calm the hives with, out now.
        pl.set(0, -1, -1, Blocks.COARSE_DIRT.defaultBlockState());
        pl.set(0, 0, -1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        // Flowers sown on the grass between the hives and the shed.
        Block[] flowers = {Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.DANDELION, Blocks.POPPY};
        for (int x = -5; x <= 5; x++) {
            for (int z = -4; z <= 1; z++) {
                boolean draw = rnd.nextInt(3) == 0;
                Block f = flowers[rnd.nextInt(flowers.length)];
                if (draw && pl.inside(pl.world(x, 0, z)) && pl.get(x, -1, z).is(Blocks.GRASS_BLOCK) && pl.get(x, 0, z).isAir()) {
                    pl.set(x, 0, z, f.defaultBlockState());
                }
            }
        }
        // The shed: four posts, a slab roof, the honey barrel, a composter and a candle on the barrel.
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {2, 4}) {
                Ruin.post(pl, x, 0, z, post, 4);
                pl.set(x, 1, z, post);
            }
        }
        Ruin.floor(pl, -2, 2, 2, 4, -1, planks, Blocks.COBBLESTONE.defaultBlockState(), 4);
        Ruin.fill(pl, -2, 2, 2, 2, 2, 4, Blocks.SPRUCE_SLAB.defaultBlockState());
        Ruin.fill(pl, -1, 0, 4, 1, 1, 4, planks);
        pl.decor(DecorStyles.RUSTIC, "lamp_table", -1, 1, 3, null, rnd, Blocks.CANDLE.defaultBlockState());
        pl.furnish(DecorStyles.RUSTIC, "pot", 0, 1, 3, null, rnd);
        pl.set(1, 0, 3, Blocks.COMPOSTER.defaultBlockState());
        pl.loot(-1, 0, 3, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), APIARY_LOOT,
                RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -5, -1, -5, 5, 2, 4, 0.02f, 0.02f, (x, z) -> Math.abs(x) <= 2 && z >= 2);
    }

    /** A beehive facing the yard, with honey in it and bees home. */
    static void hive(Placer pl, int x, int y, int z, int honey, int bees, long seed) {
        BlockPos p = pl.world(x, y, z);
        if (!pl.inside(p)) {
            return;
        }
        pl.set(x, y, z, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.FACING, pl.turn(Direction.SOUTH))
                .setValue(BeehiveBlock.HONEY_LEVEL, honey));
        if (pl.level.getBlockEntity(p) instanceof BeehiveBlockEntity be) {
            RandomSource r = RandomSource.create(seed);
            for (int i = 0; i < bees; i++) {
                be.storeBee(BeehiveBlockEntity.Occupant.create(r.nextInt(599)));
            }
        }
    }

    /**
     * A dry-stone fold, a course of cobble capped with slabs (a block and a half: sheep can't jump it), a gate at the
     * front, hay and a trough inside, and the flock.
     */
    static void sheepfold(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        int rx = 5;
        int rz = 3 + rnd.nextInt(2);
        // No clearing: the grass inside stays for the flock, and each wall stone sits on its own ground.
        for (int x = -rx; x <= rx; x++) {
            for (int z = -rz; z <= rz; z++) {
                if (Math.abs(x) != rx && Math.abs(z) != rz) {
                    continue;
                }
                int g = pl.groundY(x, z) - pl.origin.getY();
                boolean mossy = rnd.nextInt(3) == 0;
                if (x == 0 && z == rz) {
                    pl.set(x, g, z, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, pl.turn(Direction.SOUTH))
                            .setValue(FenceGateBlock.IN_WALL, false));
                    pl.footing(x, g, z, Blocks.COBBLESTONE.defaultBlockState(), 4);
                    continue;
                }
                pl.set(x, g, z, mossy ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                pl.footing(x, g, z, Blocks.COBBLESTONE.defaultBlockState(), 4);
                pl.set(x, g + 1, z, mossy ? Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState() : Blocks.COBBLESTONE_SLAB.defaultBlockState());
                for (int y = g + 2; y <= 3; y++) {
                    pl.set(x, y, z, Placer.air());
                }
            }
        }
        // Hay against the back wall, a trough in the corner.
        int hay = 2 + rnd.nextInt(3);
        int[] hayGround = {pl.groundY(-rx + 1, -rz + 1) - pl.origin.getY(), pl.groundY(-rx + 2, -rz + 1) - pl.origin.getY()};
        for (int i = 0; i < hay; i++) {
            pl.set(-rx + 1 + i % 2, hayGround[i % 2] + i / 2, -rz + 1,
                    Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        }
        for (int x = rx - 2; x <= rx - 1; x++) {
            int g = pl.groundY(x, -rz + 1) - pl.origin.getY();
            pl.set(x, g, -rz + 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        }
        // Keep the net beside the hay, just inside the rear wall, clear of the gate.
        int peg = pl.groundY(0, -rz) - pl.origin.getY();
        int net = pl.groundY(0, -rz + 1) - pl.origin.getY();
        if (net == peg)
            pl.decor(DecorStyles.RUSTIC, "camp_net", 0, net, -rz + 1, Direction.SOUTH, rnd, Placer.air());
        // The shepherd's barrel by the gate, outside.
        int gb = pl.groundY(2, rz + 1) - pl.origin.getY();
        pl.loot(2, gb, rz + 1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), FOLD_LOOT,
                RandomSource.create(piece.seed));
        // The flock.
        int flock = 3 + rnd.nextInt(4);
        RandomSource spawn = RandomSource.create(piece.seed ^ 0xF10CL);
        for (int i = 0; i < flock; i++) {
            int x = rnd.nextInt(2 * rx - 3) - rx + 2;
            int z = rnd.nextInt(2 * rz - 1) - rz + 1;
            pl.spawn(EntityType.SHEEP, x, pl.groundY(x, z) - pl.origin.getY(), z, spawn);
        }
        Ruin.weather(pl, rnd, -rx, -1, -rz, rx, 2, rz, 0.03f, 0f, (x, z) -> false);
    }
}
