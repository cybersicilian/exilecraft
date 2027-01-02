package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Passive incomplete-frame receiver denial; no native process is started. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProofBoundary23GameTest {
    private ProofBoundary23GameTest() {}

    @GameTest(template="empty", batch="proofboundary23")
    public static void incompleteReceiverPreservesNativeState(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 3, 3));
        var at = root.east();
        var chamber = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:supernova_chamber"))
                .orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        level.setBlockAndUpdate(root, chamber.defaultBlockState());
        level.setBlockAndUpdate(at, frame.setValue(MachineFrame.STAGED, true));
        var owner = level.getBlockEntity(root);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "com.crist.celestech.supernova.CamaraSupernovaBE"), "native chamber missing");
        var part = (FormedPartBlockEntity) level.getBlockEntity(at);
        part.set(root, frame, null);
        part.nativeDesign("celestech:supernova_chamber/camara_supernova/horizontal/0");
        part.rack().replace(Direction.EAST, FacadeItem.stack(FrameSocket.Role.RECEIVER, PanelGrade.STEEL));

        // Snapshot only after fixture setup; the native entity owns this state.
        var before = owner.saveWithFullMetadata(level.registryAccess());
        h.assertTrue(NativeAccess.energy(part, Direction.EAST) == null,
                "incomplete chamber exposed a receiver");
        h.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.EAST) == null,
                "incomplete frame exposed an energy capability");
        h.assertTrue(before.equals(owner.saveWithFullMetadata(level.registryAccess())),
                "receiver denial changed native chamber state");
        var restored = BlockEntity.loadStatic(root, level.getBlockState(root), before, level.registryAccess());
        h.assertTrue(restored != null && restored.getClass() == owner.getClass(), "native state did not deserialize");
        h.assertTrue(before.equals(restored.saveWithFullMetadata(level.registryAccess())),
                "native chamber state changed on serialization round trip");
        h.succeed();
    }
}
