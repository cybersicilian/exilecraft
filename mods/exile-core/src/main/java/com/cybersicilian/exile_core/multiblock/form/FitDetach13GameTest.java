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

/** A missing frame member revokes the fitted route, not the native receiver. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitDetach13GameTest {
    private FitDetach13GameTest() {}

    @GameTest(template = "empty", batch = "fitdetach13")
    public static void missingFrameRevokesCachedReceiver(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        var host = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:cryogenizer")).orElseThrow();
        var state = host.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlock(root, state, 2);
        host.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var owner = level.getBlockEntity(root);
        h.assertTrue(owner != null, "native owner missing");
        var nativeEnergy = level.getCapability(Capabilities.EnergyStorage.BLOCK, root, Direction.EAST);
        h.assertTrue(nativeEnergy != null && nativeEnergy.canReceive(), "native receiver missing without frame");
        int before = nativeEnergy.getEnergyStored();
        h.assertTrue(nativeEnergy.receiveEnergy(1, false) == 1 && nativeEnergy.getEnergyStored() == before + 1,
                "native receiver did not operate without frame");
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
        var missing = layout.frames().stream().map(root::offset).filter(pos -> !pos.equals(receiver))
                .findFirst().orElseThrow();
        var actor = MockPlayers.join(h, "FitDetach13Fitter");
        try {
            var paid = FacadeItem.stack(FrameSocket.Role.RECEIVER, PanelGrade.STEEL);
            ServicePostsGameTest.use(actor, receiver, Direction.EAST, paid);
            h.assertTrue(paid.isEmpty(), "receiver was not mounted");
            var part = (FormedPartBlockEntity) level.getBlockEntity(receiver);
            h.assertTrue(part != null, "receiver part missing");
            var link = NativeAccess.link(part, Direction.EAST);
            var lease = level.getCapability(Capabilities.EnergyStorage.BLOCK, receiver, Direction.EAST);
            h.assertTrue(link != null && link.owner() == owner && link.open() && lease != null,
                    "original fitted route unavailable");
            before = nativeEnergy.getEnergyStored();
            h.assertTrue(lease.receiveEnergy(1, false) == 1 && nativeEnergy.getEnergyStored() == before + 1,
                    "fitted route did not operate");
            level.removeBlock(missing, false);
            h.assertTrue(!layout.fits(level, root) && !link.open() && NativeAccess.link(part, Direction.EAST) == null,
                    "missing member did not close route");
            before = nativeEnergy.getEnergyStored();
            h.assertTrue(lease.receiveEnergy(1, false) == 0 && nativeEnergy.getEnergyStored() == before,
                    "cached route accepted energy after member loss");
            h.assertTrue(nativeEnergy.receiveEnergy(1, false) == 1 && nativeEnergy.getEnergyStored() == before + 1,
                    "missing optional frame blocked native receiver");
            level.setBlockAndUpdate(missing, frame);
            h.assertTrue(layout.fits(level, root), "restored frame does not fit");
            var restored = NativeAccess.link(part, Direction.EAST);
            var fresh = level.getCapability(Capabilities.EnergyStorage.BLOCK, receiver, Direction.EAST);
            h.assertTrue(restored != null && restored.owner() == owner && restored.open() && fresh != null,
                    "fresh route unavailable after restoration");
            before = nativeEnergy.getEnergyStored();
            h.assertTrue(fresh.receiveEnergy(1, false) == 1 && nativeEnergy.getEnergyStored() == before + 1,
                    "fresh route did not operate after restoration");
            h.assertTrue(level.getBlockEntity(root) == owner, "native owner changed");
            h.succeed();
        } finally {
            MockPlayers.leave(actor);
        }
    }
}
