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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chamber-specific path checks. Does not claim native formation or containment. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CxsuperPathGameTest {
    private CxsuperPathGameTest() {}
    private static final String FAMILY = "celestech:supernova_chamber";

    @GameTest(template="empty", batch="cxsuper_path")
    public static void isolatedReceiverAndMissingExchanger(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 3, 3));
        var at = root.east();
        var chamber = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(FAMILY)).orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        level.setBlockAndUpdate(root, chamber.defaultBlockState());
        level.setBlockAndUpdate(at, frame.setValue(MachineFrame.STAGED, true));
        var owner = level.getBlockEntity(root);
        var part = (FormedPartBlockEntity) level.getBlockEntity(at);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "com.crist.celestech.supernova.CamaraSupernovaBE"), "native chamber missing or unexpected");
        part.set(root, frame, null);
        var layout = NativeFrames.get(FAMILY + "/camara_supernova/horizontal/0");
        h.assertTrue(layout != null, "chamber drawing missing");
        for (var face : Direction.values()) {
            var nativeEnergy = level.getCapability(Capabilities.EnergyStorage.BLOCK, root, face);
            h.assertTrue(SupernovaChamberAccess.permits(owner, face, FrameSocket.Role.RECEIVER)
                    == (nativeEnergy != null && nativeEnergy.canReceive()), "receiver differs from native side " + face);
        }
        part.rack().replace(Direction.EAST, FacadeItem.stack(FrameSocket.Role.RECEIVER, PanelGrade.STEEL));
        part.rack().toggleGuard(Direction.EAST);
        var link = new NativeAccess(level, layout, root, owner, part, Direction.EAST, FrameSocket.Role.RECEIVER,
                part.rack().rates(Direction.EAST), part.rack().revision(Direction.EAST), owner);
        h.assertFalse(link.open(), "incomplete native frame opened");
        h.assertFalse(DockInterlock.permits(link), "guard accepted an absent exchanger");
        h.assertTrue(DockInterlock.report(level, root, FAMILY).contains("Connect an enabled Heat Exchanger"),
                "missing exchanger diagnostic");
        part.rack().toggleGuard(Direction.EAST);
        h.assertTrue(DockInterlock.permits(link), "standard transfer did not clear optional guard");
        h.assertFalse(link.open(), "guard bypassed native formation");
        h.succeed();
    }

    private static boolean cooling(GameTestHelper h, BlockPos pump, BlockPos supply, BlockPos ret) {
        try {
            var level = h.getLevel();
            var left = level.getCapability(Capabilities.FluidHandler.BLOCK, supply, Direction.EAST);
            var right = level.getCapability(Capabilities.FluidHandler.BLOCK, ret, Direction.WEST);
            if (left == null || right == null) return false;
            var method = DockInterlock.class.getDeclaredMethod("cooling", net.minecraft.server.level.ServerLevel.class,
                    BlockPos.class, Direction.class, IFluidHandler.class, IFluidHandler.class);
            method.setAccessible(true);
            var reading = method.invoke(null, level, pump, Direction.EAST, left, right);
            var ready = reading.getClass().getDeclaredMethod("ready");
            ready.setAccessible(true);
            return (boolean) ready.invoke(reading);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Cooling decision unavailable", e);
        }
    }

    @GameTest(template="empty", batch="cxsuper_path", timeoutTicks=600)
    public static void coolingDisconnectionAndRetry(GameTestHelper h) {
        var level = h.getLevel();
        var pump = h.absolutePos(new BlockPos(5, 3, 5));
        var supply = pump.west();
        var ret = pump.east();
        level.setBlockAndUpdate(supply, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(ret, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.EAST));
        var upper = pump.above();
        level.setBlockAndUpdate(upper, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) level.getBlockEntity(upper)).generatedSpeed.setValue(16);
        var motor = pump.north();
        level.setBlockAndUpdate(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.SOUTH));
        ((CreativeMotorBlockEntity) level.getBlockEntity(motor)).generatedSpeed.setValue(16);
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, supply, Direction.EAST);
        h.assertTrue(tank != null && tank.fill(new FluidStack(Fluids.WATER, 8000),
                IFluidHandler.FluidAction.EXECUTE) > 0, "supply rejected water");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(cooling(h, pump, supply, ret), "loop not ready"))
                .thenExecute(() -> level.removeBlock(ret, false))
                .thenIdle(30).thenExecute(() -> {
                    h.assertFalse(cooling(h, pump, supply, ret), "disconnected return stayed ready");
                    level.setBlockAndUpdate(ret, AllBlocks.FLUID_TANK.getDefaultState());
                })
                .thenWaitUntil(() -> h.assertTrue(cooling(h, pump, supply, ret), "loop did not recover"))
                .thenSucceed();
    }
}
