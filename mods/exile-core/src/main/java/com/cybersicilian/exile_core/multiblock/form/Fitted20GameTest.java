package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Passive no-input observation with an independently disconnected gas fitting. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted20GameTest {
    private Fitted20GameTest() {}

    @GameTest(template = "empty", batch = "fitted20_no_input", timeoutTicks = 100)
    public static void emptyFurnaceDeniesWorkAfterGasDisconnect(GameTestHelper h) throws ReflectiveOperationException {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(6, 4, 6));
        var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:plasma_arc_furnace")).orElseThrow();
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockAndUpdate(root, state);
        block.setPlacedBy(world, root, state, null, ItemStack.EMPTY);
        var owner = world.getBlockEntity(root);
        h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"), "native controller missing");
        owner.getClass().getMethod("comprobarEstructura").invoke(owner);
        h.assertTrue(Boolean.TRUE.equals(owner.getClass().getMethod("isFormado").invoke(owner)),
                "native furnace did not form");
        var layout = NativeFrames.layouts().values().stream()
                .filter(d -> d.drawing().block().equals("celestech:plasma_arc_furnace") && d.owner(owner))
                .findFirst().orElseThrow();
        h.assertTrue(layout.anchor(world, root), "native anchor missing");
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:cobalt_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset : layout.frames()) {
            h.assertTrue(world.isEmptyBlock(root.offset(offset)), "frame overlaps native structure");
            world.setBlockAndUpdate(root.offset(offset), frame);
        }
        BlockPos gasPos = null;
        Direction gasFace = null;
        for (var offset : layout.sockets()) {
            for (var face : Direction.Plane.HORIZONTAL) {
                if (layout.allows(offset, face, FrameSocket.Role.FLUID)
                        && FrameSocket.clear(world, root.offset(offset), face)
                        && NativeRoutes.permits("celestech:plasma_arc_furnace", owner, face, FrameSocket.Role.FLUID)) {
                    gasPos = root.offset(offset); gasFace = face; break;
                }
            }
            if (gasPos != null) break;
        }
        h.assertTrue(gasPos != null && gasFace != null, "configured gas site missing");
        var player = MockPlayers.join(h, "Fitted20Gas");
        try {
            var paid = FacadeItem.stack(FrameSocket.Role.FLUID, PanelGrade.COBALT);
            player.setPos(gasPos.relative(gasFace, 2).getBottomCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND, paid);
            var hit = new BlockHitResult(gasPos.getCenter().relative(gasFace, .5), gasFace, gasPos, false);
            world.getBlockState(gasPos).useItemOn(paid, world, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(paid.isEmpty(), "gas fitting not installed");
            var gas = world.getCapability(Capabilities.FluidHandler.BLOCK, gasPos, gasFace);
            var nativeGas = world.getCapability(Capabilities.FluidHandler.BLOCK, root, gasFace);
            var items = world.getCapability(Capabilities.ItemHandler.BLOCK, root, gasFace);
            h.assertTrue(gas != null && nativeGas != null && items != null && items.getSlots() > 0, "native gas or item inspection unavailable");
            for (int i = 0; i < items.getSlots(); i++) h.assertTrue(items.getStackInSlot(i).isEmpty(), "furnace input is not empty");
            var argon = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("celestech:argon")).orElseThrow();
            var offer = new FluidStack(argon, 100);
            h.assertTrue(gas.fill(offer, FluidAction.SIMULATE) > 0, "connected gas route cannot accept native argon");
            int before = 0;
            for (int i = 0; i < nativeGas.getTanks(); i++) before += nativeGas.getFluidInTank(i).getAmount();
            int accepted = gas.fill(offer, FluidAction.EXECUTE);
            int staged = 0;
            for (int i = 0; i < nativeGas.getTanks(); i++) staged += nativeGas.getFluidInTank(i).getAmount();
            h.assertTrue(accepted > 0 && staged - before == accepted,
                    "connected gas fitting did not transfer into native storage");
            var reading = EquipmentCE02.read(world, root, Direction.NORTH);
            h.assertTrue(reading != null && reading.contains("progress 0%"), "initial passive zero progress unavailable");
            world.removeBlock(gasPos, false);
            h.assertTrue(gas.fill(offer, FluidAction.EXECUTE) == 0, "disconnected gas handle accepted input");
            int after = 0;
            for (int i = 0; i < nativeGas.getTanks(); i++) after += nativeGas.getFluidInTank(i).getAmount();
            h.assertTrue(staged == after, "disconnected gas handle changed storage");
            h.runAfterDelay(20, () -> {
                var later = EquipmentCE02.read(world, root, Direction.NORTH);
                h.assertTrue(world.getBlockEntity(root) == owner && later != null && later.contains("progress 0%"), "empty furnace progressed or controller vanished");
                for (int i = 0; i < items.getSlots(); i++) h.assertTrue(items.getStackInSlot(i).isEmpty(), "empty inventory changed");
                h.succeed();
            });
        } finally {
            MockPlayers.leave(player);
        }
    }
}
