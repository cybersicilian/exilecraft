package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paid receiver detachment from the north-facing Cryogenizer drawing. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted13GameTest {
    private Fitted13GameTest() {}

    @GameTest(template = "empty", batch = "fitted13_detachment")
    public static void paidReceiverDetachRefundsAndRevokesRoute(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        var host = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:cryogenizer")).orElseThrow();
        var state = host.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlock(root, state, 2);
        host.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var owner = level.getBlockEntity(root);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "com.crist.celestech.criogenia.CriogenizadorBE"), "native owner missing");
        try {
            owner.getClass().getMethod("comprobarEstructura").invoke(owner);
            h.assertTrue(Boolean.TRUE.equals(owner.getClass().getMethod("isFormado").invoke(owner)),
                    "native Cryogenizer formation failed");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("native Cryogenizer formation API unavailable", e);
        }
        var layout = NativeFrames.get("celestech:cryogenizer/cryogenizer/horizontal/0");
        h.assertTrue(layout != null && layout.anchor(level, root), "native drawing missing");
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset : layout.frames()) {
            h.assertTrue(level.isEmptyBlock(root.offset(offset)), "frame position occupied");
            level.setBlockAndUpdate(root.offset(offset), frame);
        }
        h.assertTrue(layout.fits(level, root), "frame does not fit");
        var receiver = root.offset(1, -1, 0);
        h.assertTrue(layout.allows(receiver.subtract(root), Direction.EAST, FrameSocket.Role.RECEIVER),
                "receiver socket missing");
        var actor = MockPlayers.join(h, "Fitted13Fitter");
        try {
            actor.getAbilities().instabuild = false;
            var paid = FacadeItem.stack(FrameSocket.Role.RECEIVER, PanelGrade.STEEL);
            var fitting = paid.getItem();
            int before = actor.getInventory().countItem(fitting);
            ServicePostsGameTest.use(actor, receiver, Direction.EAST, paid);
            h.assertTrue(paid.isEmpty(), "receiver was not paid");
            var part = (FormedPartBlockEntity) level.getBlockEntity(receiver);
            h.assertTrue(part != null && part.rack().role(Direction.EAST) == FrameSocket.Role.RECEIVER,
                    "receiver was not mounted");
            var link = NativeAccess.link(part, Direction.EAST);
            h.assertTrue(link != null && link.owner() == owner && link.open(), "native route unavailable");
            var lease = level.getCapability(Capabilities.EnergyStorage.BLOCK, receiver, Direction.EAST);
            h.assertTrue(lease != null && lease.canReceive(), "receiver capability unavailable");
            var tool = BuiltInRegistries.ITEM.stream().map(ItemStack::new)
                    .filter(FormService::isTool).findFirst().orElseThrow();
            ServicePostsGameTest.use(actor, receiver, Direction.EAST, tool);
            h.assertTrue(!MachineFrame.staged(level.getBlockState(receiver)), "receiver remained staged");
            h.assertTrue(level.getBlockState(receiver).is(frame.getBlock()), "frame was removed");
            h.assertTrue(actor.getInventory().countItem(fitting) == before + 1, "paid receiver not refunded once");
            h.assertTrue(!link.open() && lease.receiveEnergy(1, false) == 0, "detached route still accepts energy");
            h.assertTrue(level.getBlockEntity(root) == owner && layout.anchor(level, root), "native owner changed");
            h.succeed();
        } finally {
            MockPlayers.leave(actor);
        }
    }
}
