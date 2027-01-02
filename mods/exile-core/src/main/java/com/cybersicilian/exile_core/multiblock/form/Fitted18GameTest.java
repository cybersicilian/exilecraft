package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Admission after replacement only; this does not exercise a formed mill or a recipe. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted18GameTest {
    private Fitted18GameTest() {}

    @GameTest(template = "empty", batch = "fitted18_remount_admission")
    public static void replacedMillCannotReuseOldSidedAuthorization(GameTestHelper h) {
        var pos = new BlockPos(3, 1, 3);
        var block = BuiltInRegistries.BLOCK.getOptional(
                ResourceLocation.parse("celestech:magnetic_rolling_mill")).orElseThrow();
        h.setBlock(pos, block);
        var old = h.getBlockEntity(pos);
        h.assertTrue(old != null && old.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"),
                "native mill controller missing");
        h.getLevel().removeBlock(old.getBlockPos(), false);
        h.assertTrue(old.isRemoved(), "old controller not removed");
        h.setBlock(pos, block);
        var replacement = h.getBlockEntity(pos);
        h.assertTrue(replacement != null && replacement != old
                && replacement.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"),
                "native replacement missing");
        for (var face : Direction.values()) {
            for (var role : new FrameSocket.Role[] {
                    FrameSocket.Role.INPUT, FrameSocket.Role.OUTPUT, FrameSocket.Role.RECEIVER}) {
                h.assertFalse(MagneticRollingMillAccess.permits(old, face, role), "stale controller authorized " + role);
                h.assertFalse(MagneticRollingMillAccess.permits(replacement, face, role), "unformed replacement authorized " + role);
            }
        }
        h.succeed();
    }
}
