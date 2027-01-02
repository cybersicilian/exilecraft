package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Isolated refinery coverage; native formation and storage remain authoritative. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OxrefinePathGameTest {
    private static final String HOST = "oritech:refinery_block";
    private static final String DRAWING = HOST + "/refinery_block/horizontal/0";
    private OxrefinePathGameTest() {}

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    private static void assemble(GameTestHelper h, BlockPos root) {
        var level = h.getLevel();
        var owner = level.getBlockEntity(root);
        try {
            var facing = owner.getClass().getMethod("getFacingForMultiblock").invoke(owner);
            var positions = (List<?>) owner.getClass().getMethod("getCorePositions").invoke(owner);
            var rotate = Class.forName("rearth.oritech.util.Geometry")
                    .getMethod("rotatePosition", Vec3i.class, Direction.class);
            h.assertTrue(!positions.isEmpty(), "native refinery did not declare core cells");
            for (var offset : positions) {
                var delta = (Vec3i) rotate.invoke(null, offset, facing);
                level.setBlockAndUpdate(root.offset(delta), block("oritech:machine_core_1"));
            }
            var formed = owner.getClass().getMethod("initMultiblock", BlockState.class)
                    .invoke(owner, level.getBlockState(root));
            h.assertTrue(Boolean.TRUE.equals(formed) && OritechCores.attached(owner), "native refinery failed to form");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("native refinery formation API unavailable", e);
        }
    }

    @GameTest(template = "empty", batch = "oxrefine_path")
    public static void blockedMountAndDisconnectedRetry(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        level.setBlockAndUpdate(root, block(HOST).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        assemble(h, root);
        var owner = level.getBlockEntity(root);
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(level, root), "formed refinery drawing unavailable");
        var at = root.offset(1, 0, 2);
        var side = Direction.EAST;
        h.assertTrue(layout.allows(at.subtract(root), side, FrameSocket.Role.OUTPUT), "output socket changed");
        var frame = block("exile_core:cobalt_machine_frame");
        for (var offset : layout.frames()) {
            h.assertTrue(level.getBlockState(root.offset(offset)).isAir(), "frame would replace native structure");
            level.setBlockAndUpdate(root.offset(offset), frame);
        }
        var missing = layout.frames().stream().filter(p -> !root.offset(p).equals(at)).findFirst().orElseThrow();
        level.setBlockAndUpdate(root.offset(missing), Blocks.AIR.defaultBlockState());
        var player = MockPlayers.join(h, "RefineryFitter");
        try {
            player.setPos(at.relative(side, 2).getBottomCenter());
            var fitting = FacadeItem.stack(FrameSocket.Role.OUTPUT, PanelGrade.COBALT);
            player.setItemInHand(InteractionHand.MAIN_HAND, fitting);
            var hit = new BlockHitResult(at.getCenter().relative(side, .5), side, at, false);
            level.getBlockState(at).useItemOn(fitting, level, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(fitting.getCount() == 1, "incomplete frame consumed fitting");
            level.setBlockAndUpdate(root.offset(missing), frame);
            h.assertTrue(layout.fits(level, root), "restored frame does not fit");
            level.getBlockState(at).useItemOn(fitting, level, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(fitting.isEmpty(), "retry did not mount and pay for output");
            var part = (FormedPartBlockEntity) level.getBlockEntity(at);
            var link = NativeAccess.link(part, side);
            h.assertTrue(link != null && link.owner() == owner, "fitting lost its native owner");
            var stock = level.getCapability(Capabilities.ItemHandler.BLOCK, root, side);
            h.assertTrue(stock instanceof IItemHandlerModifiable && stock.getSlots() > 1, "native stock fixture unavailable");
            ((IItemHandlerModifiable) stock).setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 4));
            var output = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            h.assertTrue(output != null && output.extractItem(1, 1, true).getCount() == 1
                    && stock.getStackInSlot(1).getCount() == 4, "simulation altered native stock");
            level.setBlockAndUpdate(root.offset(missing), Blocks.AIR.defaultBlockState());
            h.assertTrue(output.extractItem(1, 1, false).isEmpty() && stock.getStackInSlot(1).getCount() == 4,
                    "disconnected frame debited stock through a stale capability");
            level.setBlockAndUpdate(root.offset(missing), frame);
            var retry = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            h.assertTrue(retry != null && retry.extractItem(1, 1, false).getCount() == 1
                    && stock.getStackInSlot(1).getCount() == 3, "restored route did not retry once");
            h.assertTrue(level.getBlockEntity(root) == owner && layout.anchor(level, root), "native owner or formation changed");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "oxrefine_path")
    public static void fitted45RestoresOnlyMountedSide(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        level.setBlockAndUpdate(root, block(HOST).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        assemble(h, root);
        var owner = level.getBlockEntity(root);
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(level, root), "formed refinery drawing unavailable");
        var at = root.offset(1, 0, 2);
        var side = Direction.EAST;
        h.assertTrue(layout.allows(at.subtract(root), side, FrameSocket.Role.OUTPUT), "output socket changed");
        var frame = block("exile_core:cobalt_machine_frame");
        for (var offset : layout.frames()) {
            h.assertTrue(level.getBlockState(root.offset(offset)).isAir(), "frame would replace native structure");
            level.setBlockAndUpdate(root.offset(offset), frame);
        }
        var missing = layout.frames().stream().filter(p -> !root.offset(p).equals(at)).findFirst().orElseThrow();
        level.setBlockAndUpdate(root.offset(missing), Blocks.AIR.defaultBlockState());
        var player = MockPlayers.join(h, "Fitted45Fitter");
        try {
            player.setPos(at.relative(side, 2).getBottomCenter());
            var fitting = FacadeItem.stack(FrameSocket.Role.OUTPUT, PanelGrade.COBALT);
            player.setItemInHand(InteractionHand.MAIN_HAND, fitting);
            var hit = new BlockHitResult(at.getCenter().relative(side, .5), side, at, false);
            level.getBlockState(at).useItemOn(fitting, level, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(fitting.getCount() == 1, "incomplete frame consumed fitting");
            level.setBlockAndUpdate(root.offset(missing), frame);
            h.assertTrue(layout.fits(level, root), "restored frame does not fit");
            level.getBlockState(at).useItemOn(fitting, level, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(fitting.isEmpty(), "retry did not mount and pay for output");
            var part = (FormedPartBlockEntity) level.getBlockEntity(at);
            var link = NativeAccess.link(part, side);
            h.assertTrue(link != null && link.owner() == owner, "fitting lost its native owner");
            var stock = level.getCapability(Capabilities.ItemHandler.BLOCK, root, side);
            h.assertTrue(stock instanceof IItemHandlerModifiable && stock.getSlots() > 1, "native stock fixture unavailable");
            ((IItemHandlerModifiable) stock).setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 4));
            var output = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            h.assertTrue(output != null && output.extractItem(1, 1, true).getCount() == 1
                    && stock.getStackInSlot(1).getCount() == 4, "simulation altered native stock");
            level.setBlockAndUpdate(root.offset(missing), Blocks.AIR.defaultBlockState());
            h.assertTrue(output.extractItem(1, 1, false).isEmpty() && stock.getStackInSlot(1).getCount() == 4,
                    "disconnected frame debited stock through a stale capability");
            level.setBlockAndUpdate(root.offset(missing), frame);
            h.assertTrue(NativeAccess.items(part, side.getOpposite()) == null,
                    "unfitted opposite side exposed an item route after restoration");
            var retry = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            h.assertTrue(retry != null && retry.extractItem(1, 1, false).getCount() == 1
                    && stock.getStackInSlot(1).getCount() == 3, "restored route did not retry once");
            h.assertTrue(NativeAccess.items(part, side.getOpposite()) == null
                    && stock.getStackInSlot(1).getCount() == 3, "wrong side changed stock or became available");
            h.assertTrue(level.getBlockEntity(root) == owner && layout.anchor(level, root), "native owner or formation changed");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "oxrefine_path", timeoutTicks = 180)
    public static void expandedColumnDisconnectAndRetry(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        level.setBlockAndUpdate(root, block(HOST).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        assemble(h, root);
        var owner = level.getBlockEntity(root);
        var first = root.above(2);
        var last = root.above(3);
        h.assertTrue(level.isEmptyBlock(first) && level.isEmptyBlock(last), "native module sites obstructed");
        level.setBlockAndUpdate(first, block("oritech:refinery_module_block").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        assemble(h, first);
        level.setBlockAndUpdate(last, block("oritech:refinery_module_block").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        assemble(h, last);
        h.runAfterDelay(40, () -> {
            try {
                var count = owner.getClass().getMethod("getModuleCount");
                var storage = owner.getClass().getMethod("getFluidStorageForModule", BlockPos.class);
                h.assertTrue(((Integer) count.invoke(owner)) == 2, "two native stages not detected");
                String diagnosis = EquipmentOR02.read(level, root, Direction.EAST);
                h.assertTrue(diagnosis != null && diagnosis.contains("Native fraction modules: 2/2"),
                        "diagnosis did not reflect the two connected native stages");
                var firstStorage = storage.invoke(owner, first);
                var lastStorage = storage.invoke(owner, last);
                h.assertTrue(firstStorage != null && lastStorage != null && firstStorage != lastStorage,
                        "expanded fractions do not have distinct native storage");
                var firstPort = level.getCapability(Capabilities.FluidHandler.BLOCK, first, Direction.EAST);
                var lastPort = level.getCapability(Capabilities.FluidHandler.BLOCK, last, Direction.EAST);
                h.assertTrue(firstPort != null && lastPort != null, "native module fluid connections unavailable");
                // Seed the native fraction stores; the tested extraction uses the actual module ports.
                var nativeStack = Class.forName("dev.architectury.fluid.FluidStack");
                var create = nativeStack.getMethod("create", net.minecraft.world.level.material.Fluid.class, long.class);
                var insert = firstStorage.getClass().getMethod("insert", nativeStack, boolean.class);
                h.assertTrue(((Long) insert.invoke(firstStorage, create.invoke(null, Fluids.WATER, 500L), false)) == 500L
                        && ((Long) insert.invoke(lastStorage, create.invoke(null, Fluids.LAVA, 500L), false)) == 500L,
                        "could not seed distinct native fractions");
                h.assertTrue(firstPort.getFluidInTank(0).getFluid() == Fluids.WATER
                        && lastPort.getFluidInTank(0).getFluid() == Fluids.LAVA, "module ports mixed fraction identity");
                h.assertTrue(firstPort.drain(100, IFluidHandler.FluidAction.SIMULATE).getAmount() == 100
                        && firstPort.getFluidInTank(0).getAmount() == 500, "simulated draw spent a fraction");
                h.assertTrue(firstPort.drain(100, IFluidHandler.FluidAction.EXECUTE).getFluid() == Fluids.WATER
                        && firstPort.getFluidInTank(0).getAmount() == 400
                        && lastPort.getFluidInTank(0).getAmount() == 500, "first fraction draw touched the last stage");
                level.setBlockAndUpdate(last, Blocks.AIR.defaultBlockState());
                h.runAfterDelay(40, () -> {
                    try {
                        h.assertTrue(((Integer) count.invoke(owner)) < 2, "removed final stage remained connected");
                        int remaining = (Integer) count.invoke(owner);
                        String diagnosisAfterRemoval = EquipmentOR02.read(level, root, Direction.EAST);
                        h.assertTrue(diagnosisAfterRemoval != null && diagnosisAfterRemoval.contains(
                                "Native fraction modules: " + remaining + "/2"),
                                "diagnosis did not reflect the remaining native stages");
                        level.setBlockAndUpdate(last, block("oritech:refinery_module_block").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                        assemble(h, last);
                        h.runAfterDelay(40, () -> {
                            try {
                                h.assertTrue(((Integer) count.invoke(owner)) == 2 && storage.invoke(owner, last) != null,
                                        "replaced final stage did not reconnect");
                                var restored = level.getCapability(Capabilities.FluidHandler.BLOCK, last, Direction.EAST);
                                h.assertTrue(restored != null && restored.getFluidInTank(0).getFluid() == Fluids.LAVA
                                        && restored.getFluidInTank(0).getAmount() == 500,
                                        "last fraction did not survive stage reconnection");
                                h.assertTrue(level.getBlockEntity(root) == owner, "controller replaced during retry");
                                h.succeed();
                            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
                        });
                    } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
                });
            } catch (ReflectiveOperationException e) { throw new AssertionError("native module API unavailable", e); }
        });
    }

    /** This isolated delegate probes routing policy; it does not simulate a refinery recipe. */
    private static final class TwoTanks implements IFluidHandler {
        final FluidTank feed = new FluidTank(1000);
        final FluidTank fraction = new FluidTank(1000);
        public int getTanks() { return 2; }
        public FluidStack getFluidInTank(int tank) { return tank == 0 ? feed.getFluid() : fraction.getFluid(); }
        public int getTankCapacity(int tank) { return 1000; }
        public boolean isFluidValid(int tank, FluidStack stack) { return true; }
        public int fill(FluidStack stack, FluidAction action) { return feed.fill(stack, action); }
        public FluidStack drain(FluidStack stack, FluidAction action) { return fraction.drain(stack, action); }
        public FluidStack drain(int amount, FluidAction action) { return fraction.drain(amount, action); }
    }

    @GameTest(template = "empty", batch = "oxrefine_path")
    public static void controllerFeedAndFractionStaySeparate(GameTestHelper h) {
        var nativeTanks = new TwoTanks();
        nativeTanks.feed.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        nativeTanks.fraction.fill(new FluidStack(Fluids.LAVA, 500), IFluidHandler.FluidAction.EXECUTE);
        var inlet = RefineryBlockAccess.fluids(nativeTanks, true);
        var outlet = RefineryBlockAccess.fluids(nativeTanks, false);
        h.assertTrue(inlet.getTanks() == 1 && inlet.getFluidInTank(0).getFluid() == Fluids.WATER
                && outlet.getTanks() == 1 && outlet.getFluidInTank(0).getFluid() == Fluids.LAVA, "tank identity crossed");
        h.assertTrue(inlet.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty()
                && outlet.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE) == 0
                && outlet.drain(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE).isEmpty(), "wrong direction accepted");
        h.assertTrue(outlet.drain(100, IFluidHandler.FluidAction.SIMULATE).getAmount() == 100
                && nativeTanks.fraction.getFluidAmount() == 500, "simulation spent fraction");
        h.assertTrue(outlet.drain(100, IFluidHandler.FluidAction.EXECUTE).getAmount() == 100
                && nativeTanks.fraction.getFluidAmount() == 400 && nativeTanks.feed.getFluidAmount() == 500,
                "fraction withdrawal touched feed or spent wrong amount");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "oxrefine_path")
    public static void taintedDrawingRemainsGated(GameTestHelper h) {
        h.assertTrue(RetrofitPlans.available(Integer.MAX_VALUE).stream().noneMatch(d ->
                d.id().getPath().startsWith("oritech/tainted_refinery_block/")), "tainted refinery offered for new acquisition");
        h.succeed();
    }
}
