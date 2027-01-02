package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Exercise real Create flow; this does not operate or assert safety of a reactor. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CoolingCycleGameTest {
    private CoolingCycleGameTest() {}

    private static IFluidHandler tank(ServerLevel level, BlockPos pos, Direction face) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face);
    }

    private static IFluidHandler interlockTank(ServerLevel level, BlockPos pos, Direction face) {
        try {
            var method = DockInterlock.class.getDeclaredMethod("tank", ServerLevel.class, BlockPos.class, Direction.class);
            method.setAccessible(true);
            return (IFluidHandler) method.invoke(null, level, pos, face);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("Tank decision unavailable", ex);
        }
    }

    private static void fill(GameTestHelper h, BlockPos pos, Direction face) {
        var handler = tank(h.getLevel(), pos, face);
        h.assertTrue(handler != null && handler.fill(new FluidStack(Fluids.WATER, 8000),
                IFluidHandler.FluidAction.EXECUTE) > 0, "Create supply did not accept water");
    }

    /* Probe the actual private decision rather than writing synthetic Create flow records.
       The outer rack-selection and guarded-transfer path still needs a formed native fixture. */
    private static boolean cooling(ServerLevel level, BlockPos pump, IFluidHandler supply, IFluidHandler ret) {
        try {
            var method = DockInterlock.class.getDeclaredMethod("cooling", ServerLevel.class, BlockPos.class,
                    Direction.class, IFluidHandler.class, IFluidHandler.class);
            method.setAccessible(true);
            var reading = method.invoke(null, level, pump, Direction.EAST, supply, ret);
            var ready = reading.getClass().getDeclaredMethod("ready");
            ready.setAccessible(true);
            return (boolean) ready.invoke(reading);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("Cooling decision unavailable", ex);
        }
    }

    private static boolean flow(ServerLevel level, BlockPos pump) {
        try {
            var type = Class.forName(DockInterlock.class.getName() + "$CreateFlow");
            var method = type.getDeclaredMethod("circulating", ServerLevel.class, BlockPos.class, Direction.class);
            method.setAccessible(true);
            return (boolean) method.invoke(null, level, pump, Direction.EAST);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("Create flow check unavailable", ex);
        }
    }

    private static void motor(ServerLevel level, BlockPos at, Direction facing) {
        level.setBlockAndUpdate(at, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, facing));
        ((CreativeMotorBlockEntity) level.getBlockEntity(at)).generatedSpeed.setValue(16);
    }

    private static void ready(GameTestHelper h, BlockPos pump, BlockPos supply, BlockPos ret) {
        var level = h.getLevel();
        var left = tank(level, supply, Direction.EAST);
        var right = tank(level, ret, Direction.WEST);
        h.assertTrue(left != null && right != null && cooling(level, pump, left, right)
                && right.getFluidInTank(0).getAmount() > 0, "water loop has not circulated into return");
    }

    @GameTest(template="empty", batch="cooling_cycle", timeoutTicks=600)
    public static void realWaterFlowLosesEachConnection(GameTestHelper h) {
        var level = h.getLevel();
        var pump = h.absolutePos(new BlockPos(5, 3, 5));
        var supply = pump.west();
        var ret = pump.east();
        level.setBlockAndUpdate(supply, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(ret, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.EAST));
        // Only the motor on the pump's shaft axis connects; both use the same speed.
        motor(level, pump.above(), Direction.DOWN);
        motor(level, pump.north(), Direction.SOUTH);
        fill(h, supply, Direction.EAST);
        h.startSequence().thenWaitUntil(() -> ready(h, pump, supply, ret))
            .thenExecute(() -> level.removeBlock(supply, false))
            .thenIdle(30).thenExecute(() -> {
                h.assertTrue(!flow(level, pump), "cut supply retained both completed water connections");
                level.setBlockAndUpdate(supply, AllBlocks.FLUID_TANK.getDefaultState());
                fill(h, supply, Direction.EAST);
            })
            .thenWaitUntil(() -> ready(h, pump, supply, ret))
            .thenExecute(() -> level.removeBlock(ret, false))
            .thenIdle(30).thenExecute(() -> {
                h.assertTrue(!flow(level, pump), "cut return retained both completed water connections");
                level.setBlockAndUpdate(ret, AllBlocks.FLUID_TANK.getDefaultState());
            })
            .thenWaitUntil(() -> ready(h, pump, supply, ret))
            .thenExecute(() -> {
                h.assertTrue(interlockTank(level, supply, Direction.EAST) != null && flow(level, pump),
                        "live equipment was not accepted");
                var tankEntity = level.getBlockEntity(supply);
                tankEntity.setRemoved();
                h.assertTrue(interlockTank(level, supply, Direction.EAST) == null,
                        "removed tank entity remained eligible");
                var pumpEntity = level.getBlockEntity(pump);
                pumpEntity.setRemoved();
                h.assertTrue(!flow(level, pump), "removed pump entity retained flow evidence");
            })
            .thenSucceed();
    }

    @GameTest(template="empty", batch="cooling_cycle")
    public static void exchangerAdmissionAndReactorMonitorOnly(GameTestHelper h) {
        var exchanger = (FrameTool) FrameTool.stack("heat_exchanger", PanelGrade.STEEL).getItem();
        var other = (FrameTool) FrameTool.stack("pressure_vessel", PanelGrade.STEEL).getItem();
        for (var family : new String[]{"celestech:supernova_chamber", "oritech:cooler_block",
                "celestech:cryogenizer", "celestech:gas_centrifuge", "celestech:pem_electrolyzer",
                "celestech:plasma_arc_furnace"}) {
            h.assertTrue(DockInterlock.bank(family) == DockInterlock.COOLING
                    && DockInterlock.accepts(family, exchanger) && !DockInterlock.accepts(family, other),
                    "wrong cooling accessory " + family);
        }
        var reactor = "celestech:dwarf_reactor";
        h.assertTrue(DockInterlock.bank(reactor) == DockInterlock.MONITOR
                && DockInterlock.accepts(reactor, exchanger), "reactor monitor accessory");
        for (var role : Role.values()) {
            h.assertTrue(!DockInterlock.canArm(DockInterlock.MONITOR, role), "reactor monitor armed " + role);
            h.assertTrue(DockInterlock.canArm(DockInterlock.COOLING, role) == (role == Role.RECEIVER),
                    "unexpected cooling guard " + role);
        }
        var root = h.absolutePos(new BlockPos(4, 2, 4));
        h.getLevel().setBlockAndUpdate(root, Blocks.STONE.defaultBlockState());
        var report = DockInterlock.report(h.getLevel(), root, reactor);
        h.assertTrue(report != null && report.contains("Connect an enabled Heat Exchanger")
                && report.contains("External water loop only") && report.contains("own console"),
                "missing or overstated reactor monitor report");
        if (ModList.get().isLoaded("celestech")) {
            var nativeBlock = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(reactor)).orElseThrow();
            h.getLevel().setBlockAndUpdate(root, nativeBlock.defaultBlockState());
            var owner = h.getLevel().getBlockEntity(root);
            h.assertTrue(owner != null, "missing native reactor entity");
            for (var face : Direction.values())
                h.assertTrue(!DwarfReactorAccess.permits(owner, face, Role.RECEIVER),
                        "monitor manufactured reactor receiver access " + face);
        }
        h.succeed();
    }
}
