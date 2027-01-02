package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Proposed pinned CelesTech integration test. Native machine remains the work and stock owner. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CxgasPathGameTest {
    private static final String HOST = "celestech:gas_centrifuge";
    private static final String DRAWING = HOST + "/gas_centrifuge/horizontal/0";
    private static final IFluidHandler.FluidAction EXECUTE = IFluidHandler.FluidAction.EXECUTE;
    private static final IFluidHandler.FluidAction SIMULATE = IFluidHandler.FluidAction.SIMULATE;
    private CxgasPathGameTest() {}

    private static net.minecraft.world.level.block.Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    private static FluidStack fluid(String id, int amount) {
        return new FluidStack(BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(id)).orElseThrow(), amount);
    }

    private static void use(ServerLevel level, ServerPlayer actor, BlockPos at, Direction face, ItemStack item) {
        actor.setPos(at.relative(face, 2).getBottomCenter());
        actor.setItemInHand(InteractionHand.MAIN_HAND, item);
        var hit = new BlockHitResult(at.getCenter().relative(face, .5), face, at, false);
        level.getBlockState(at).useItemOn(item, level, actor, InteractionHand.MAIN_HAND, hit);
    }

    private static FluidTank[] tanks(Object owner) {
        try {
            return (FluidTank[]) owner.getClass().getMethod("tanques").invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Pinned native tanks unavailable", e);
        }
    }

    private static IEnergyStorage nativeEnergy(Object owner) {
        try {
            return (IEnergyStorage) owner.getClass().getMethod("energia").invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Pinned native energy unavailable", e);
        }
    }

    private static float speed(Object owner) {
        try {
            return (float) owner.getClass().getMethod("velocidad").invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Pinned native rotor unavailable", e);
        }
    }

    private static void assertRotorReadout(GameTestHelper h, ServerLevel world, BlockPos root, Object owner) {
        float actual = speed(owner);
        int energyBefore = nativeEnergy(owner).getEnergyStored();
        String reading = NativeRoutes.instrument(world, root, Direction.NORTH, HOST);
        String expected = String.format(Locale.ROOT, "; rotor %.2f", actual);
        h.assertTrue(reading != null && reading.contains(expected), "monitor does not report native rotor: " + reading);
        h.assertTrue(speed(owner) == actual && nativeEnergy(owner).getEnergyStored() == energyBefore,
                "monitor changed rotor or energy");
    }

    @GameTest(template = "empty", batch = "cxgas_path", timeoutTicks = 1600)
    public static void paidAirAndSortedProductsSurviveInterruption(GameTestHelper h) {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        var machine = block(HOST);
        var state = machine.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockAndUpdate(root, state);
        machine.setPlacedBy(world, root, state, null, ItemStack.EMPTY);
        var owner = world.getBlockEntity(root);
        h.assertTrue(owner != null, "native controller missing");
        try {
            owner.getClass().getMethod("comprobarEstructura").invoke(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Native formation check unavailable", e);
        }
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(world, root), "native two-block formation missing");
        var frame = block("exile_core:cobalt_machine_frame");
        for (var offset : layout.frames()) world.setBlockAndUpdate(root.offset(offset), frame.defaultBlockState());
        h.assertTrue(layout.fits(world, root), "centrifuge frame does not fit");
        var feedAt = root.offset(1, -1, -1);
        var drainAt = root.offset(-1, -1, -1);
        var powerAt = root.offset(1, -1, 0);
        var actor = MockPlayers.join(h, "GasFitter");
        var feedItem = FacadeItem.stack(FrameSocket.Role.FLUID, PanelGrade.COBALT);
        var approach = feedAt.north();
        h.assertTrue(world.isEmptyBlock(approach), "feed approach occupied before obstruction");
        world.setBlockAndUpdate(approach, Blocks.STONE.defaultBlockState());
        use(world, actor, feedAt, Direction.NORTH, feedItem);
        h.assertTrue(!feedItem.isEmpty() && !MachineFrame.staged(world.getBlockState(feedAt)),
                "blocked fitting consumed payment");
        world.setBlockAndUpdate(approach, Blocks.AIR.defaultBlockState());
        use(world, actor, feedAt, Direction.NORTH, feedItem);
        h.assertTrue(feedItem.isEmpty(), "feed fitting retry was not paid and mounted");
        var drainItem = FacadeItem.stack(FrameSocket.Role.DRAIN, PanelGrade.COBALT);
        var powerItem = FacadeItem.stack(FrameSocket.Role.RECEIVER, PanelGrade.COBALT);
        use(world, actor, drainAt, Direction.NORTH, drainItem);
        use(world, actor, powerAt, Direction.EAST, powerItem);
        h.assertTrue(drainItem.isEmpty() && powerItem.isEmpty(), "product or power fitting missing");
        var feed = world.getCapability(Capabilities.FluidHandler.BLOCK, feedAt, Direction.NORTH);
        var drain = world.getCapability(Capabilities.FluidHandler.BLOCK, drainAt, Direction.NORTH);
        var power = world.getCapability(Capabilities.EnergyStorage.BLOCK, powerAt, Direction.EAST);
        h.assertTrue(feed != null && drain != null && power != null, "native sided routes unavailable");
        var nativeTanks = tanks(owner);
        h.assertTrue(nativeTanks.length == 4, "unexpected native tank layout");
        h.assertTrue(feed.fill(fluid("minecraft:lava", 1000), SIMULATE) == 0, "invalid feed accepted");
        h.assertTrue(feed.drain(1, EXECUTE).isEmpty() && drain.fill(fluid("celestech:air", 1), EXECUTE) == 0,
                "fitting reversed its direction");
        var spare = root.offset(0, -1, 1);
        h.assertTrue(drain.getTanks() > 0 && world.setBlockAndUpdate(spare, Blocks.AIR.defaultBlockState())
                && !layout.fits(world, root), "frame did not disconnect");
        h.assertTrue(feed.fill(fluid("celestech:air", 1000), EXECUTE) == 0 && drain.getTanks() == 0
                && nativeTanks[0].getFluidAmount() == 0, "disconnected lease exposed tank or transferred feed");
        h.assertTrue(world.setBlockAndUpdate(spare, frame.defaultBlockState()) && layout.fits(world, root)
                && world.getBlockEntity(root) == owner, "frame repair lost native owner");
        h.assertTrue(feed.fill(fluid("celestech:air", 1000), EXECUTE) == 0 && drain.getTanks() == 0
                && nativeTanks[0].getFluidAmount() == 0, "old fluid lease revived after repair");
        var repairedFeed = world.getCapability(Capabilities.FluidHandler.BLOCK, feedAt, Direction.NORTH);
        var repairedDrain = world.getCapability(Capabilities.FluidHandler.BLOCK, drainAt, Direction.NORTH);
        h.assertTrue(repairedFeed != null && repairedDrain != null && repairedDrain.getTanks() > 0,
                "repaired fluid fittings did not expose fresh native routes");
        int initial = nativeTanks[0].getFluidAmount();
        int simulated = repairedFeed.fill(fluid("celestech:air", 1000), SIMULATE);
        h.assertTrue(simulated > 0 && nativeTanks[0].getFluidAmount() == initial, "feed simulation changed stock");
        var powerPart = (FormedPartBlockEntity) world.getBlockEntity(powerAt);
        int before = nativeEnergy(owner).getEnergyStored();
        powerPart.rack().toggleGuard(Direction.EAST);
        h.assertTrue(power.receiveEnergy(1000, false) == 0 && power.getEnergyStored() == 0,
                "stale guarded power lease stayed open");
        var guarded = world.getCapability(Capabilities.EnergyStorage.BLOCK, powerAt, Direction.EAST);
        h.assertTrue((guarded == null || guarded.receiveEnergy(1000, false) == 0)
                && nativeEnergy(owner).getEnergyStored() == before,
                "missing exchanger admitted guarded FE");
        powerPart.rack().toggleGuard(Direction.EAST);
        var freshPower = world.getCapability(Capabilities.EnergyStorage.BLOCK, powerAt, Direction.EAST);
        h.assertTrue(freshPower != null && freshPower.getEnergyStored() == before, "guard changed native energy");
        var products = new String[]{"celestech:nitrogen", "celestech:oxygen", "celestech:argon"};
        int[] amounts = {700, 200, 100};
        int[] receipts = {0, 0, 0};
        assertRotorReadout(h, world, root, owner);
        var runningSpeed = new float[]{0};
        var accepted = new int[]{0};
        var received = new int[]{0};
        h.startSequence().thenWaitUntil(() -> {
            accepted[0] += repairedFeed.fill(fluid("celestech:air", 1000 - accepted[0]), EXECUTE);
            received[0] += freshPower.receiveEnergy(10000, false);
            h.assertTrue(accepted[0] == 1000 && received[0] > 0, "native feed or FE denied; configure native ports");
        }).thenWaitUntil(() -> {
            freshPower.receiveEnergy(10000, false);
            h.assertTrue(speed(owner) > 0, "native rotor did not spin up");
        }).thenWaitUntil(() -> {
            freshPower.receiveEnergy(10000, false);
            h.assertTrue(nativeTanks[1].getFluidAmount() >= 700 && nativeTanks[2].getFluidAmount() >= 200
                    && nativeTanks[3].getFluidAmount() >= 100, "native air separation not complete");
        }).thenExecute(() -> {
            h.assertTrue(nativeTanks[0].getFluidAmount() == 0, "native input was not consumed");
            runningSpeed[0] = speed(owner);
            h.assertTrue(runningSpeed[0] > 0, "native rotor stopped before receipt");
            assertRotorReadout(h, world, root, owner);
        }).thenWaitUntil(() -> {
            h.assertTrue(speed(owner) < runningSpeed[0], "native rotor did not coast down without feed");
            assertRotorReadout(h, world, root, owner);
            h.assertTrue(repairedFeed.fill(fluid("minecraft:lava", 1000), EXECUTE) == 0,
                    "invalid feed accepted during coast-down");
        }).thenExecute(() -> {
            for (int i = 0; i < products.length; i++) {
                var request = fluid(products[i], amounts[i]);
                h.assertTrue(nativeTanks[i + 1].getFluid().is(request.getFluid()), "wrong native product column");
                var preview = repairedDrain.drain(request, SIMULATE);
                h.assertTrue(preview.is(request.getFluid()) && preview.getAmount() > 0
                        && nativeTanks[i + 1].getFluidAmount() == amounts[i], "product simulation changed stock or selection");
            }
        }).thenWaitUntil(() -> {
            for (int i = 0; i < products.length; i++) {
                if (receipts[i] == amounts[i]) continue;
                var request = fluid(products[i], amounts[i] - receipts[i]);
                var receipt = repairedDrain.drain(request, EXECUTE);
                h.assertTrue(receipt.isEmpty() || receipt.is(request.getFluid()), "wrong sorted product receipt");
                receipts[i] += receipt.getAmount();
                h.assertTrue(nativeTanks[i + 1].getFluidAmount() + receipts[i] == amounts[i],
                        "receipt does not match native debit");
            }
            h.assertTrue(receipts[0] == 700 && receipts[1] == 200 && receipts[2] == 100,
                    "sorted product receipt not complete");
        }).thenExecute(() -> {
            h.assertTrue(world.getBlockEntity(root) == owner && layout.anchor(world, root), "native owner replaced");
            MockPlayers.leave(actor);
        }).thenSucceed();
    }
}
