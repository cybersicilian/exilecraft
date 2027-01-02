package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Native formation and paid receiver; the water loop gates only that fitting. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CxcryogenPathGameTest {
    private static final String HOST = "celestech:cryogenizer";
    private static final String DRAWING = HOST + "/cryogenizer/horizontal/0";
    private CxcryogenPathGameTest() {}

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    /** Use CelesTech's two-block placement and its own formation check. */
    private static void form(GameTestHelper h, BlockPos root, Block host) {
        var level = h.getLevel();
        var state = host.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlock(root, state, 2);
        host.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        try {
            var owner = level.getBlockEntity(root);
            h.assertTrue(owner != null && owner.getClass().getName().equals(
                    "com.crist.celestech.criogenia.CriogenizadorBE"), "wrong native owner");
            owner.getClass().getMethod("comprobarEstructura").invoke(owner);
            h.assertTrue(Boolean.TRUE.equals(owner.getClass().getMethod("isFormado").invoke(owner)),
                    "native Cryogenizer formation failed");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("native Cryogenizer formation API unavailable", e);
        }
    }

    private static void motor(GameTestHelper h, BlockPos pos, Direction facing) {
        var level = h.getLevel();
        level.setBlockAndUpdate(pos, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, facing));
        ((CreativeMotorBlockEntity) level.getBlockEntity(pos)).generatedSpeed.setValue(16);
    }

    @GameTest(template = "empty", batch = "cxcryogen_path", timeoutTicks = 600)
    public static void blockedMountAndStoppedPumpRecover(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        form(h, root, block(HOST));
        var owner = level.getBlockEntity(root);
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(level, root), "missing formed native drawing");
        var frame = block("exile_core:steel_machine_frame").defaultBlockState();
        for (var offset : layout.frames()) {
            h.assertTrue(level.isEmptyBlock(root.offset(offset)), "native structure occupies frame position " + offset);
            level.setBlockAndUpdate(root.offset(offset), frame);
        }
        h.assertTrue(layout.fits(level, root), "Cryogenizer frame does not fit");
        var receiver = root.offset(1, -1, 0);
        var service = root.offset(0, -1, 1);
        h.assertTrue(layout.allows(receiver.subtract(root), Direction.EAST, Role.RECEIVER)
                && layout.allows(service.subtract(root), Direction.SOUTH, Role.UPGRADE), "missing authorized sockets");
        var actor = MockPlayers.join(h, "CryogenFitter");
        try {
            var paid = FacadeItem.stack(Role.RECEIVER, PanelGrade.STEEL);
            level.setBlockAndUpdate(receiver.east(), Blocks.STONE.defaultBlockState());
            ServicePostsGameTest.use(actor, receiver, Direction.EAST, paid);
            h.assertTrue(paid.getCount() == 1 && !MachineFrame.staged(level.getBlockState(receiver)),
                    "blocked receiver consumed the fitting");
            level.removeBlock(receiver.east(), false);
            ServicePostsGameTest.use(actor, receiver, Direction.EAST, paid);
            h.assertTrue(paid.isEmpty(), "receiver retry failed");
            var part = (FormedPartBlockEntity) level.getBlockEntity(receiver);
            var link = NativeAccess.link(part, Direction.EAST);
            h.assertTrue(link != null && link.owner() == owner && link.open(), "native receiver link unavailable");
            var exchanger = FrameTool.stack("heat_exchanger", PanelGrade.STEEL);
            ServicePostsGameTest.use(actor, service, Direction.SOUTH, exchanger);
            h.assertTrue(exchanger.isEmpty(), "heat exchanger was not mounted");
            actor.setShiftKeyDown(true);
            ServicePostsGameTest.use(actor, receiver, Direction.EAST, ItemStack.EMPTY);
            actor.setShiftKeyDown(false);
            h.assertTrue(part.rack().guarded(Direction.EAST), "player could not arm receiver");
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, receiver, Direction.EAST);
            var nativeEnergy = level.getCapability(Capabilities.EnergyStorage.BLOCK, root, Direction.EAST);
            h.assertTrue(energy != null && nativeEnergy != null && nativeEnergy.canReceive(), "native receiver unavailable");
            int before = nativeEnergy.getEnergyStored();
            h.assertTrue(energy.receiveEnergy(1, false) == 0 && nativeEnergy.getEnergyStored() == before,
                    "dry guard accepted energy");

            // For a south-facing exchanger RackGrid puts the pump two blocks out,
            // supply east and return west (clockwise from south is west).
            var pump = service.south(2);
            var supply = pump.east();
            var ret = pump.west();
            level.setBlockAndUpdate(supply, AllBlocks.FLUID_TANK.getDefaultState());
            level.setBlockAndUpdate(ret, AllBlocks.FLUID_TANK.getDefaultState());
            level.setBlockAndUpdate(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState()
                    .setValue(BlockStateProperties.FACING, Direction.WEST));
            var drive = pump.above();
            motor(h, drive, Direction.DOWN);
            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, supply, Direction.WEST);
            h.assertTrue(tank != null && tank.fill(new FluidStack(Fluids.WATER, 8000),
                    IFluidHandler.FluidAction.EXECUTE) > 0, "water supply unavailable");
            h.startSequence().thenWaitUntil(() -> {
                h.assertTrue(DockInterlock.permits(NativeAccess.link(part, Direction.EAST)), "waiting for circulation");
            }).thenExecute(() -> {
                var returned = level.getCapability(Capabilities.FluidHandler.BLOCK, ret, Direction.EAST);
                h.assertTrue(returned != null && returned.getFluidInTank(0).getAmount() > 0,
                        "circulation did not reach the return tank");
                int old = nativeEnergy.getEnergyStored();
                h.assertTrue(energy.receiveEnergy(1, false) == 1 && nativeEnergy.getEnergyStored() == old + 1,
                        "circulation did not admit native energy");
                level.removeBlock(drive, false);
            }).thenWaitUntil(() -> {
                h.assertFalse(DockInterlock.permits(NativeAccess.link(part, Direction.EAST)), "pump still running");
            }).thenExecute(() -> {
                int old = nativeEnergy.getEnergyStored();
                h.assertTrue(energy.receiveEnergy(1, false) == 0 && nativeEnergy.getEnergyStored() == old,
                        "stopped pump accepted energy");
                motor(h, drive, Direction.DOWN);
            }).thenWaitUntil(() -> {
                h.assertTrue(DockInterlock.permits(NativeAccess.link(part, Direction.EAST)), "waiting for restarted circulation");
            }).thenExecute(() -> {
                int old = nativeEnergy.getEnergyStored();
                h.assertTrue(energy.receiveEnergy(1, false) == 1 && nativeEnergy.getEnergyStored() == old + 1,
                        "receiver did not recover after restart");
                h.assertTrue(level.getBlockEntity(root) == owner && layout.anchor(level, root), "native owner lost");
                MockPlayers.leave(actor);
            }).thenSucceed();
        } catch (RuntimeException | Error e) {
            MockPlayers.leave(actor);
            throw e;
        }
    }
}
