package com.cybersicilian.exile_frontier.sandswimmer;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A surfaced swimmer must resume its surface phase after a chunk reload (#2183). */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SandSwimmerGameTest {
    private SandSwimmerGameTest() {}

    @GameTest(template = "empty")
    public static void surfacedSwimmerResumesAfterLoad(GameTestHelper helper) {
        SandSwimmerEntity swimmer = helper.spawnWithNoFreeWill(SandSwimmers.SAND_SWIMMER.get(), new BlockPos(1, 2, 1));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Buried", false);
        swimmer.readAdditionalSaveData(tag);
        helper.assertTrue(!swimmer.buried() && swimmer.swim().up(), "surfaced swimmer must resume its surface phase");
        tag.putBoolean("Buried", true);
        SandSwimmerEntity buried = helper.spawnWithNoFreeWill(SandSwimmers.SAND_SWIMMER.get(), new BlockPos(3, 2, 1));
        buried.readAdditionalSaveData(tag);
        helper.assertTrue(buried.buried() && !buried.swim().up(), "buried swimmer must remain buried");
        swimmer.discard();
        buried.discard();
        helper.succeed();
    }
}
