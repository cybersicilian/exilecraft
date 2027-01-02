package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Read-only identity checks; does not operate or form the chamber. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted23GameTest {
    private Fitted23GameTest() {}

    @GameTest(template="empty", batch="fitted23_identity")
    public static void panelIdentityAfterReplacement(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 3, 3));
        var chamber = BuiltInRegistries.BLOCK.getOptional(
                ResourceLocation.parse("celestech:supernova_chamber")).orElseThrow();
        level.setBlockAndUpdate(pos, chamber.defaultBlockState());
        var owner = level.getBlockEntity(pos);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "com.crist.celestech.supernova.CamaraSupernovaBE"), "native chamber missing or unexpected");
        h.assertTrue(SupernovaChamberAccess.permits(owner, Direction.EAST, FrameSocket.Role.PANEL),
                "live chamber panel rejected");
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var replacement = level.getBlockEntity(pos);
        h.assertTrue(replacement != null && replacement != owner, "replacement entity missing");
        h.assertFalse(SupernovaChamberAccess.permits(replacement, Direction.EAST, FrameSocket.Role.PANEL),
                "incompatible owner accepted");
        h.assertFalse(SupernovaChamberAccess.permits(owner, Direction.EAST, FrameSocket.Role.PANEL),
                "detached chamber accepted");
        h.succeed();
    }
}
