package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.ThermalExposure;
import com.cybersicilian.exile.rules.ThermalExposure.Material;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.world.RoomSummaries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ThermalRoomsGameTest {
    private ThermalRoomsGameTest() {}

    private static void roof(ServerLevel level, BlockPos o, Block block) {
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++)
            level.setBlock(o.offset(x, 4, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void freezeAndThawAPoolAndCauldron(GameTestHelper h) {
        var level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var start = o.offset(1, 1, 1);
        var pool = o.offset(2, 1, 2);
        var pot = o.offset(3, 1, 3);
        try {
            TestRooms.stoneBox(level, o);
            roof(level, o, Blocks.BLUE_ICE);
            level.setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
            var water = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2);
            level.setBlockAndUpdate(pot, water);
            for (int i = 1; i <= 3; i++) {
                h.assertTrue(DampRooms.pulse(level, start, i * DampExposure.INTERVAL), "closed ice room");
                h.assertTrue(level.getBlockState(pool).is(i < 3 ? Blocks.WATER : Blocks.ICE), "ice on third sample");
            }
            var frozen = level.getBlockState(pot);
            h.assertTrue(frozen.is(Blocks.POWDER_SNOW_CAULDRON) && frozen.getValue(LayeredCauldronBlock.LEVEL) == 2,
                    "freeze without filling");
            roof(level, o, Blocks.MAGMA_BLOCK);
            for (int i = 4; i <= 6; i++) DampRooms.pulse(level, start, i * DampExposure.INTERVAL);
            h.assertTrue(level.getBlockState(pool).is(Blocks.WATER) && level.getFluidState(pool).isSource(), "pool returns");
            h.assertTrue(level.getBlockState(pot) == water, "cauldron fill survives both changes");
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void leaveOccupiedAndCoveredWaterAlone(GameTestHelper h) {
        var level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var pool = o.offset(2, 1, 2);
        var covered = pool.east();
        var item = new net.minecraft.world.entity.item.ItemEntity(level, pool.getX() + 0.5, pool.getY() + 0.5,
                pool.getZ() + 0.5, new net.minecraft.world.item.ItemStack(Blocks.STONE));
        try {
            TestRooms.stoneBox(level, o);
            roof(level, o, Blocks.BLUE_ICE);
            level.setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(covered, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(covered.above(), Blocks.GLASS.defaultBlockState());
            h.assertTrue(level.addFreshEntity(item), "occupied pool");
            var start = o.offset(1, 1, 1);
            for (int i = 1; i <= 3; i++) {
                h.assertTrue(DampRooms.pulse(level, start, i * DampExposure.INTERVAL), "chilled pool");
            }
            h.assertTrue(level.getBlockState(pool).is(Blocks.WATER), "never encase an entity");
            h.assertTrue(level.getBlockState(covered).is(Blocks.WATER), "no air above");
            item.discard();
            level.removeBlock(start.above(3), false);
            h.assertTrue(!DampRooms.pulse(level, start, 4 * DampExposure.INTERVAL), "open roof ends the effect");
            h.assertTrue(level.getBlockState(pool).is(Blocks.WATER), "exposure stopped");
            h.succeed();
        } finally {
            item.discard();
            TestRooms.clear(level, o);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void gradualMeltAndProtectedWater(GameTestHelper h) {
        var level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var start = o.offset(1, 1, 1);
        var snow = o.offset(2, 1, 2);
        var packed = o.offset(3, 1, 2);
        try {
            TestRooms.stoneBox(level, o);
            level.setBlockAndUpdate(snow, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
            level.setBlockAndUpdate(packed, Blocks.PACKED_ICE.defaultBlockState());
            level.setBlockAndUpdate(packed.north(), Blocks.BLUE_ICE.defaultBlockState());
            var room = RoomSummaries.roomAround(level, start, 128);
            h.assertTrue(room != null && room.enclosed(), "room for direct phase checks");
            for (int i = 1; i <= 8; i++) {
                var thermal = new ThermalWeathering();
                thermal.visit(snow, level.getBlockState(snow));
                thermal.visit(packed, level.getBlockState(packed));
                thermal.visit(packed.north(), level.getBlockState(packed.north()));
                thermal.apply(level, room, ThermalExposure.STRONG_HEAT, i * DampExposure.INTERVAL);
                if (i == 1) h.assertTrue(level.getBlockState(snow).getValue(SnowLayerBlock.LAYERS) == 2, "one layer per pulse");
                if (i == 3) h.assertTrue(level.getBlockState(snow).isAir(), "no source from loose snow");
                if (i == 6) h.assertTrue(level.getBlockState(packed).is(Blocks.ICE), "packed ice softens first");
            }
            h.assertTrue(level.getBlockState(packed).is(Blocks.WATER), "softened ice melts");
            h.assertTrue(level.getBlockState(packed.north()).is(Blocks.BLUE_ICE), "blue ice stays solid");
            h.assertTrue(ThermalWeathering.material(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 2)) == null,
                    "flowing water is protected");
            h.assertTrue(ThermalWeathering.material(Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true)) == null,
                    "waterlogged block is protected");
            for (var block : java.util.List.of(Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.FROSTED_ICE)) {
                var s = block.defaultBlockState();
                Material material = ThermalWeathering.material(s);
                h.assertTrue(ThermalWeathering.result(material, s, false).is(Blocks.WATER), "meltwater");
                h.assertTrue(ThermalWeathering.result(material, s, true).isAir(), "ultrawarm evaporation");
            }
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }
}
