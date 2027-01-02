package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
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
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Native furnace and paid faces; do not replace native formation or its port configuration. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CxarcPathGameTest {
    private static final String HOST = "celestech:plasma_arc_furnace";
    private CxarcPathGameTest() {}
    private record Site(BlockPos at, Direction face) {}

    private static Site site(GameTestHelper h, NativeFrames.Layout layout, BlockPos root, Role role, BlockPos... occupied) {
        for (var offset : layout.sockets()) for (var face : Direction.Plane.HORIZONTAL) {
            if (java.util.Arrays.stream(occupied).noneMatch(root.offset(offset)::equals)
                    && layout.allows(offset, face, role) && FrameSocket.clear(h.getLevel(), root.offset(offset), face)
                    && (role == Role.PANEL || NativeRoutes.permits(HOST, h.getLevel().getBlockEntity(root), face, role)))
                return new Site(root.offset(offset), face);
        }
        throw new AssertionError("No native-enabled " + role + " side; configure the furnace port");
    }

    private static void click(ServerLevel world, ServerPlayer player, Site site, ItemStack stack) {
        player.setPos(site.at().relative(site.face(), 2).getBottomCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(site.at().getCenter().relative(site.face(), .5), site.face(), site.at(), false);
        world.getBlockState(site.at()).useItemOn(stack, world, player, InteractionHand.MAIN_HAND, hit);
    }

    @GameTest(template = "empty", batch = "cxarc_path", timeoutTicks = 200)
    public static void paidFurnaceRecoversFromBrokenFrame(GameTestHelper h) throws ReflectiveOperationException {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(6, 4, 6));
        var furnace = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(HOST)).orElseThrow();
        var state = furnace.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockAndUpdate(root, state);
        furnace.setPlacedBy(world, root, state, null, ItemStack.EMPTY);
        var owner = world.getBlockEntity(root);
        h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"),
                "pinned furnace controller missing");
        owner.getClass().getMethod("comprobarEstructura").invoke(owner);
        h.assertTrue(Boolean.TRUE.equals(owner.getClass().getMethod("isFormado").invoke(owner)),
                "native placement did not form the furnace");
        var heat = owner.getClass().getMethod("calor").invoke(owner);
        h.assertTrue(heat instanceof Number && Float.isFinite(((Number) heat).floatValue()), "native heat unavailable");
        var readout = EquipmentCE02.read(world, root, Direction.NORTH);
        h.assertTrue(readout != null && readout.contains("heat " + Math.round(((Number) heat).floatValue()) + " C"),
                "furnace heat readout differs from native getter");
        var layout = NativeFrames.layouts().values().stream().filter(d -> d.drawing().block().equals(HOST) && d.owner(owner))
                .findFirst().orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:cobalt_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset : layout.frames()) {
            h.assertTrue(world.isEmptyBlock(root.offset(offset)), "frame overlaps native furnace " + offset);
            world.setBlockAndUpdate(root.offset(offset), frame);
        }
        var panel = site(h, layout, root, Role.PANEL);
        var missing = layout.frames().stream().filter(p -> !layout.sockets().contains(p)).findFirst().orElseThrow();
        world.removeBlock(root.offset(missing), false);
        var player = MockPlayers.join(h, "CxarcFitter");
        try {
            var paid = FacadeItem.stack(Role.PANEL, PanelGrade.COBALT);
            click(world, player, panel, paid);
            h.assertTrue(paid.getCount() == 1 && !MachineFrame.staged(world.getBlockState(panel.at())),
                    "incomplete frame consumed or staged the panel");
            world.setBlockAndUpdate(root.offset(missing), frame);
            click(world, player, panel, paid);
            h.assertTrue(paid.isEmpty(), "panel retry failed after frame repair");
            var gasSite = site(h, layout, root, Role.FLUID, panel.at());
            var gasPaid = FacadeItem.stack(Role.FLUID, PanelGrade.COBALT);
            click(world, player, gasSite, gasPaid);
            h.assertTrue(gasPaid.isEmpty(), "native gas fitting was not installed");
            var gas = world.getCapability(Capabilities.FluidHandler.BLOCK, gasSite.at(), gasSite.face());
            var nativeGas = world.getCapability(Capabilities.FluidHandler.BLOCK, root, gasSite.face());
            h.assertTrue(gas != null && nativeGas != null, "gas route unavailable");
            var argon = BuiltInRegistries.FLUID.stream().filter(f -> {
                var id = BuiltInRegistries.FLUID.getKey(f);
                return id.getNamespace().equals("celestech") && id.getPath().equals("argon");
            }).findFirst().orElseThrow();
            var offer = new FluidStack(argon, 100);
            int quote = gas.fill(offer, IFluidHandler.FluidAction.SIMULATE);
            h.assertTrue(quote > 0 && nativeGas.fill(offer, IFluidHandler.FluidAction.SIMULATE) >= quote,
                    "native argon was not accepted on configured side");
            h.assertTrue(gas.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE) == 0
                    && gas.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "gas route bypassed native restrictions");
            var receiverSite = site(h, layout, root, Role.RECEIVER, panel.at(), gasSite.at());
            var receiverPaid = FacadeItem.stack(Role.RECEIVER, PanelGrade.COBALT);
            click(world, player, receiverSite, receiverPaid);
            h.assertTrue(receiverPaid.isEmpty(), "native receiver fitting was not installed");
            var power = world.getCapability(Capabilities.EnergyStorage.BLOCK, receiverSite.at(), receiverSite.face());
            var nativePower = world.getCapability(Capabilities.EnergyStorage.BLOCK, root, receiverSite.face());
            h.assertTrue(power != null && nativePower != null && nativePower.receiveEnergy(10, true) > 0,
                    "native receiver unavailable or full");
            player.setShiftKeyDown(true);
            click(world, player, receiverSite, ItemStack.EMPTY);
            var receiverPart = (FormedPartBlockEntity) world.getBlockEntity(receiverSite.at());
            h.assertTrue(receiverPart.rack().guarded(receiverSite.face()), "player failed to arm cooling guard");
            var guarded = world.getCapability(Capabilities.EnergyStorage.BLOCK, receiverSite.at(), receiverSite.face());
            int before = nativePower.getEnergyStored();
            h.assertTrue(power.receiveEnergy(10, false) == 0 && guarded != null
                    && guarded.receiveEnergy(10, false) == 0 && nativePower.getEnergyStored() == before,
                    "missing heat exchanger did not block FE");
            click(world, player, receiverSite, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            var unguarded = world.getCapability(Capabilities.EnergyStorage.BLOCK, receiverSite.at(), receiverSite.face());
            h.assertTrue(!receiverPart.rack().guarded(receiverSite.face()) && unguarded != null
                    && unguarded.receiveEnergy(10, false) > 0, "standard FE did not resume after guard removal");
            world.removeBlock(root.offset(missing), false);
            h.assertTrue(gas.fill(offer, IFluidHandler.FluidAction.EXECUTE) == 0,
                    "stale gas lease remained live after disconnection");
            world.setBlockAndUpdate(root.offset(missing), frame);
            var retry = world.getCapability(Capabilities.FluidHandler.BLOCK, gasSite.at(), gasSite.face());
            int beforeGas = 0;
            for (int i = 0; i < nativeGas.getTanks(); i++) beforeGas += nativeGas.getFluidInTank(i).getAmount();
            h.assertTrue(retry != null, "gas endpoint did not return after frame repair");
            int accepted = retry.fill(offer, IFluidHandler.FluidAction.EXECUTE);
            int afterGas = 0;
            for (int i = 0; i < nativeGas.getTanks(); i++) afterGas += nativeGas.getFluidInTank(i).getAmount();
            h.assertTrue(accepted > 0 && afterGas - beforeGas == accepted,
                    "gas did not resume into native storage after frame repair");
            h.assertTrue(retry.drain(accepted, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                    "fitted gas port drained protected native stock");
            h.assertTrue(world.getBlockEntity(root) == owner && layout.anchor(world, root), "native owner or formation changed");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }
}
