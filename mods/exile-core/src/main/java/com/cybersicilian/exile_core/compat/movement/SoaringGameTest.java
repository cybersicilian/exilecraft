package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The soaring draught's updraft (#2704): a glider under open sky is lifted, one under a roof is not, and one already
 * climbing faster than the lift keeps its own climb. The gliding check is Paraglider's, so this calls the lift itself;
 * it passes (skips) without Paraglider ({@code -PwithMovement}), as {@link GliderGusts} loads only with it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SoaringGameTest {
    private SoaringGameTest() {}

    @GameTest(template = "empty")
    public static void openSkyLiftsAGlider(GameTestHelper helper) {
        if (!ModList.get().isLoaded("paraglider")) {
            helper.succeed();
            return;
        }
        ServerPlayer p = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos open = helper.absolutePos(new BlockPos(1, 2, 1));
        p.moveTo(open.getX() + 0.5, open.getY(), open.getZ() + 0.5);
        p.setDeltaMovement(0, -0.1, 0);
        helper.assertTrue(GliderGusts.soar(p) && p.getDeltaMovement().y == GliderGusts.SOAR_LIFT, "open sky didn't lift the glider");

        p.setDeltaMovement(0, 0.8, 0);
        helper.assertTrue(!GliderGusts.soar(p) && p.getDeltaMovement().y == 0.8, "a faster climb was slowed to the lift");

        BlockPos roofed = helper.absolutePos(new BlockPos(3, 2, 3));
        helper.setBlock(new BlockPos(3, 5, 3), Blocks.STONE);
        p.moveTo(roofed.getX() + 0.5, roofed.getY(), roofed.getZ() + 0.5);
        p.setDeltaMovement(Vec3.ZERO);
        helper.assertTrue(!GliderGusts.soar(p), "a glider under a roof was lifted");
        helper.succeed();
    }
}
