package com.cybersicilian.exile_core.power.wind;

import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Retired towers remain recoverable. Standalone bearings use native sail counts. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WindMillGameTest {
    private WindMillGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_windmill", timeoutTicks = 200)
    public static void aRestoredMillTurnsItsWindshaftUntilTheSweepIsBlocked(GameTestHelper h) {
        if (!FormGameTest.placeable(WindMill.ID)) {
            ExileCore.LOGGER.warn("WindMillGameTest skipped: {} is not placeable here (no Create?)", WindMill.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(WindMill.ID).orElseThrow().pattern();
        FormGameTest.Frame f = FormGameTest.build(h, WindMill.ID, FormGameTest.hammer());
        standDoor(h, f, pattern);
        MultiblockPattern.Cell b = cells(pattern, 'B').get(0);
        BlockPos shaft = h.absolutePos(f.controller().offset(b.dx(), b.dy(), b.dz()));
        BlockState bearing = level.getBlockState(shaft);
        h.assertTrue(bearing.hasProperty(BlockStateProperties.FACING), "the windshaft cell holds no facing bearing: " + bearing);
        level.setBlockAndUpdate(shaft, bearing.setValue(BlockStateProperties.FACING, Direction.SOUTH));   // out of the cap's front
        h.assertTrue(!WindShafts.owned(level.getBlockEntity(shaft)), "a loose bearing was claimed");
        h.assertTrue(FormGameTest.strike(h, f) != FormService.Outcome.FORMED, "the retired tower formed anew");
        com.cybersicilian.exile_core.multiblock.form.WindSaveFixture.restore(h, f.controller());
        h.assertTrue(WindShafts.owned(level.getBlockEntity(shaft)), "the restored shaft has no exclusive owner");
        if (!(h.getBlockEntity(f.controller()) instanceof FormedMasterBlockEntity master)) {
            h.fail("no master after forming the windmill");
            return;
        }
        h.assertTrue(WindMill.shaft(master).filter(shaft::equals).isPresent(), "the formed mill lost its kept windshaft");
        var brake = Fittings.port(master, "brake").orElseThrow();
        level.setBlockAndUpdate(brake.at(), Blocks.LEVER.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, brake.face()).setValue(BlockStateProperties.POWERED, true));
        h.assertTrue(WindMill.read(master).halt() == WindMill.Halt.BRAKE && WindMill.read(master).rpm() == 0,
                "the lever failed to brake the shaft");
        level.removeBlock(brake.at(), false);
        BlockPos blocker = shaft.relative(Direction.SOUTH).above(2);   // in the sails' disc, in front of the cap

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WindShafts.speed(level, shaft) > 0f,
                        "the mill under open sky gives its windshaft no speed: " + WindMill.read(master)))
                .thenExecute(() -> level.setBlockAndUpdate(blocker, Blocks.STONE.defaultBlockState()))
                .thenWaitUntil(() -> h.assertTrue(WindShafts.speed(level, shaft) == 0f,
                        "a block in the sails' sweep did not stop the mill: " + WindMill.read(master)))
                .thenExecute(() -> {
                    WindMill.Reading r = WindMill.read(master);
                    var pose = MachineActivity.state(master.data());
                    h.assertTrue("sweep".equals(pose.getString("status")) && pose.getFloat("rpm") == 0
                            && pose.getInt("ramp") == 0 && pose.getLong("at") == MachineActivity.local(master, blocker).asLong(),
                            "moving blades swept through a solid block");
                    h.assertTrue(r.halt() == WindMill.Halt.SWEEP && blocker.equals(r.at()),
                            "the stopped mill doesn't point at the block in its sweep: " + r);
                    level.removeBlock(blocker, false);
                    FormGameTest.clear(h, f);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_windmill", timeoutTicks = 200)
    public static void nativeSailsDriveALooseBearing(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("create")) {
            h.succeed();
            return;
        }
        Sails.run(h);
    }

    private static final class Sails {
        static void run(GameTestHelper h) {
            var world = h.getLevel();
            var at = h.absolutePos(new BlockPos(5,5,5));
            var block = com.simibubi.create.AllBlocks.WINDMILL_BEARING.get();
            world.setBlockAndUpdate(at,block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
            var bearing = (com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity) world.getBlockEntity(at);
            h.assertTrue(bearing != null && !WindShafts.owned(bearing), "loose shaft has a legacy owner");
            h.assertTrue(bearing.getGeneratedSpeed()==0, "bare bearing generated power");
            var hub = at.south();
            world.setBlockAndUpdate(hub,Blocks.OAK_LOG.defaultBlockState());
            for (var side : List.of(Direction.UP, Direction.DOWN, Direction.WEST, Direction.EAST)) {
                for (int n=1;n<=4;n++) world.setBlockAndUpdate(hub.relative(side,n), Blocks.WHITE_WOOL.defaultBlockState());
            }
            var joint = new net.minecraft.world.phys.AABB(hub.offset(-4,-4,0)).minmax(new net.minecraft.world.phys.AABB(hub.offset(4,4,0)));
            world.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(world,joint));
            bearing.assemble();
            h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(bearing.isRunning() && Math.abs(bearing.getGeneratedSpeed())>0,
                        "native sails failed to rotate"))
                .thenExecute(() -> {
                    h.assertTrue(WindShafts.speed(world,at)==0 && !WindShafts.owned(bearing), "second wind authority");
                    bearing.disassemble();
                    h.assertTrue(!bearing.isRunning() && bearing.getGeneratedSpeed()==0, "loose shaft kept power after disassembly");
                }).thenSucceed();
        }
    }

    /**
     * Stands the door whole: the frame builder sets each cell on its own, so the two halves of a door undo each other.
     * Set quietly here, lower half then upper, facing out of the front.
     */
    private static void standDoor(GameTestHelper h, FormGameTest.Frame f, MultiblockPattern pattern) {
        List<MultiblockPattern.Cell> door = cells(pattern, 'D');
        BlockState lower = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        for (int i = 0; i < door.size(); i++) {
            MultiblockPattern.Cell c = door.get(i);
            BlockState half = lower.setValue(DoorBlock.HALF, i == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            h.getLevel().setBlock(h.absolutePos(f.controller().offset(c.dx(), c.dy(), c.dz())), half,
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** The pattern's cells under {@code key} at rotation 0, lowest first. */
    private static List<MultiblockPattern.Cell> cells(MultiblockPattern pattern, char key) {
        return pattern.cells(0).stream().filter(c -> c.key() == key).sorted(Comparator.comparingInt(MultiblockPattern.Cell::dy)).toList();
    }
}
