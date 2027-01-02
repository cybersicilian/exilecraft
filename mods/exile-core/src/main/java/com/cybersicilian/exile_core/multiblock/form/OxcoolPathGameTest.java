package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Native cooler and paid fluid fitting; no synthetic power or formation shortcut. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OxcoolPathGameTest {
    private static final String HOST = "oritech:cooler_block";
    private static final String DRAWING = HOST + "/cooler_block/horizontal/0";
    private OxcoolPathGameTest() {}

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    private static BlockPos assemble(GameTestHelper h, BlockPos root) {
        var world = h.getLevel();
        var owner = world.getBlockEntity(root);
        try {
            var positions = (List<?>) owner.getClass().getMethod("getCorePositions").invoke(owner);
            h.assertTrue(positions.size() == 1, "unexpected cooler core count");
            var facing = owner.getClass().getMethod("getFacingForMultiblock").invoke(owner);
            var rotate = Class.forName("rearth.oritech.util.Geometry")
                    .getMethod("rotatePosition", Vec3i.class, Direction.class);
            var delta = (Vec3i) rotate.invoke(null, positions.getFirst(), facing);
            var core = root.offset(delta);
            world.setBlockAndUpdate(core, block("oritech:machine_core_1"));
            var formed = owner.getClass().getMethod("initMultiblock", BlockState.class)
                    .invoke(owner, world.getBlockState(root));
            h.assertTrue(Boolean.TRUE.equals(formed) && OritechCores.attached(owner), "native cooler assembly failed");
            return core;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Native cooler assembly API unavailable", e);
        }
    }

    private static Optional<?> recipe(Object owner) {
        try {
            var method = owner.getClass().getDeclaredMethod("getRecipe");
            method.setAccessible(true);
            return (Optional<?>) method.invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Cooler recipe selection unavailable", e);
        }
    }

    private static boolean stroke(Object owner, Object recipe) {
        try {
            var method = owner.getClass().getDeclaredMethod("processCraftInstance", recipe.getClass());
            method.setAccessible(true);
            return (boolean) method.invoke(owner, recipe);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Cooler stroke unavailable", e);
        }
    }

    @GameTest(template = "empty", batch = "oxcool_path", timeoutTicks = 200)
    public static void paidCoolantBlockedAndReconnected(GameTestHelper h) {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        world.setBlockAndUpdate(root, block(HOST).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        var core = assemble(h, root);
        var owner = world.getBlockEntity(root);
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(world, root), "cooler drawing or native formation missing");
        for (var offset : layout.frames()) world.setBlockAndUpdate(root.offset(offset), block("exile_core:cobalt_machine_frame"));
        h.assertTrue(layout.fits(world, root), "frame conflicts with cooler");
        var at = root.offset(-1, -1, -1);
        var side = Direction.NORTH;
        h.assertTrue(layout.allows(at.subtract(root), side, FrameSocket.Role.FLUID), "fluid socket missing");
        var player = MockPlayers.join(h, "OxcoolFitter");
        try {
            player.setPos(at.relative(side, 2).getBottomCenter());
            var paid = FacadeItem.stack(FrameSocket.Role.FLUID, PanelGrade.COBALT);
            player.setItemInHand(InteractionHand.MAIN_HAND, paid);
            var hit = new BlockHitResult(at.getCenter().relative(side, .5), side, at, false);
            world.getBlockState(at).useItemOn(paid, world, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(paid.isEmpty(), "fluid fitting was not paid");
            var part = (FormedPartBlockEntity) world.getBlockEntity(at);
            h.assertTrue(NativeAccess.link(part, side) != null, "mounted coolant route unavailable");
            var receiverAt = root.offset(1, -1, 0);
            var receiverSide = Direction.EAST;
            h.assertTrue(layout.allows(receiverAt.subtract(root), receiverSide, FrameSocket.Role.RECEIVER),
                    "receiver socket missing");
            player.setPos(receiverAt.relative(receiverSide, 2).getBottomCenter());
            var receiver = FacadeItem.stack(FrameSocket.Role.RECEIVER, PanelGrade.COBALT);
            player.setItemInHand(InteractionHand.MAIN_HAND, receiver);
            var receiverHit = new BlockHitResult(receiverAt.getCenter().relative(receiverSide, .5),
                    receiverSide, receiverAt, false);
            world.getBlockState(receiverAt).useItemOn(receiver, world, player, InteractionHand.MAIN_HAND, receiverHit);
            h.assertTrue(receiver.isEmpty(), "receiver fitting was not paid");
            var receiverPart = (FormedPartBlockEntity) world.getBlockEntity(receiverAt);
            var receiverLink = NativeAccess.link(receiverPart, receiverSide);
            h.assertTrue(receiverLink != null && DockInterlock.permits(receiverLink), "standard receiver unavailable");
            // Hold the native receiver lease across the guard revision.
            var staleEnergy = world.getCapability(Capabilities.EnergyStorage.BLOCK, receiverAt, receiverSide);
            var nativeEnergy = world.getCapability(Capabilities.EnergyStorage.BLOCK, root, receiverSide);
            var nativeItems = world.getCapability(Capabilities.ItemHandler.BLOCK, root, receiverSide);
            var nativeCoolant = world.getCapability(Capabilities.FluidHandler.BLOCK, root, side);
            h.assertTrue(staleEnergy != null && nativeEnergy != null && nativeItems != null
                    && nativeItems.getSlots() > 0 && nativeCoolant != null, "native observation unavailable");
            h.assertTrue(staleEnergy.receiveEnergy(100, true) > 0,
                    "receiver cannot accept power before guard closure");
            int beforeCoolant = nativeCoolant.getFluidInTank(0).getAmount();
            int beforePower = nativeEnergy.getEnergyStored();
            var beforeItem = nativeItems.getStackInSlot(0).copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            h.assertTrue(DockInterlock.toggle(player, receiverLink), "receiver guard toggle rejected");
            h.assertTrue(!receiverLink.open(), "guard toggle retained a stale lease");
            receiverLink = NativeAccess.link(receiverPart, receiverSide);
            h.assertTrue(receiverLink != null && !DockInterlock.permits(receiverLink)
                    && DockInterlock.report(world, root, HOST).contains("Connect an enabled Heat Exchanger"),
                    "missing exchanger did not close the paid receiver guard");
            var restrictedEnergy = world.getCapability(Capabilities.EnergyStorage.BLOCK, receiverAt, receiverSide);
            h.assertTrue(restrictedEnergy != null, "guarded receiver capability unavailable");
            h.assertTrue(staleEnergy.receiveEnergy(100, false) == 0
                    && restrictedEnergy.receiveEnergy(100, false) == 0, "closed receiver accepted power");
            h.assertTrue(nativeCoolant.getFluidInTank(0).getAmount() == beforeCoolant
                    && nativeEnergy.getEnergyStored() == beforePower
                    && ItemStack.matches(nativeItems.getStackInSlot(0), beforeItem),
                    "closed receiver changed stock, coolant or power");
            player.setShiftKeyDown(false);
            var port = world.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
            var nativeTank = world.getCapability(Capabilities.FluidHandler.BLOCK, root, side);
            h.assertTrue(port != null && nativeTank != null, "fluid capability missing");
            var water = new FluidStack(Fluids.WATER, 1000);
            h.assertTrue(port.fill(water, IFluidHandler.FluidAction.SIMULATE) > 0
                    && nativeTank.getFluidInTank(0).isEmpty(), "simulation debited supply");
            h.assertTrue(port.fill(water, IFluidHandler.FluidAction.EXECUTE) == 1000, "water supply rejected");
            var selected = recipe(owner);
            h.assertTrue(selected.isPresent(), "water recipe unavailable");
            var value = ((RecipeHolder<?>) selected.orElseThrow()).value();
            var stock = world.getCapability(Capabilities.ItemHandler.BLOCK, root, side);
            h.assertTrue(stock instanceof IItemHandlerModifiable, "native output seeding unavailable");
            var mutable = (IItemHandlerModifiable) stock;
            mutable.setStackInSlot(0, new ItemStack(Items.DIRT));
            h.assertTrue(!stroke(owner, value) && nativeTank.getFluidInTank(0).getAmount() == 1000
                    && mutable.getStackInSlot(0).is(Items.DIRT), "blocked stroke changed stock or coolant");
            mutable.setStackInSlot(0, ItemStack.EMPTY);
            h.assertTrue(stroke(owner, value) && nativeTank.getFluidInTank(0).isEmpty()
                    && mutable.getStackInSlot(0).is(Items.ICE), "retry did not pay once and produce ice");
            h.assertTrue(port.fill(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.EXECUTE) == 1,
                    "partial supply rejected");
            h.assertTrue(recipe(owner).isEmpty(), "insufficient coolant selected a recipe");
            world.removeBlock(core, false);
            h.assertTrue(port.fill(water, IFluidHandler.FluidAction.EXECUTE) == 0
                    && nativeTank.getFluidInTank(0).getAmount() == 1, "severed core left stale route open");
            assemble(h, root);
            var restored = world.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
            h.assertTrue(restored != null && restored.fill(new FluidStack(Fluids.WATER, 999),
                    IFluidHandler.FluidAction.EXECUTE) == 999 && recipe(owner).isPresent(), "reconnected supply did not retry");
            h.assertTrue(restored.drain(1, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "recipe tank exposed as return");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }
}
