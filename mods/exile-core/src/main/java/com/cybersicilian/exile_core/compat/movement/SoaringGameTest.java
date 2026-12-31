package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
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

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void openSkyLiftsAGlider(GameTestHelper helper) {
        if (!ModList.get().isLoaded("paraglider")) {
            helper.succeed();
            return;
        }
        BlockPos roof = new BlockPos(3, 5, 3);
        BlockPos feet = helper.absolutePos(roof.below(3));
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000002704"), "soaring_test"));
        p.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        // canSeeSky reads sky light. Wait for each block change to reach the light engine.
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().canSeeSky(feet.above()), "the column starts open"))
                .thenExecute(() -> {
                    p.setDeltaMovement(0, -0.1, 0);
                    helper.assertTrue(GliderGusts.soar(p) && p.getDeltaMovement().y == GliderGusts.SOAR_LIFT,
                            "open sky didn't lift the glider");
                    p.setDeltaMovement(0, 0.8, 0);
                    helper.assertTrue(!GliderGusts.soar(p) && p.getDeltaMovement().y == 0.8,
                            "a faster climb was slowed to the lift");
                    helper.setBlock(roof, Blocks.STONE);
                })
                .thenWaitUntil(() -> helper.assertFalse(helper.getLevel().canSeeSky(feet.above()), "the roof casts a shadow"))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.STONE, roof);
                    p.setDeltaMovement(Vec3.ZERO);
                    helper.assertTrue(!GliderGusts.soar(p) && p.getDeltaMovement().y == 0, "a glider under a roof was lifted");
                    helper.setBlock(roof, Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().canSeeSky(feet.above()), "the opening admits sky light"))
                .thenExecute(() -> {
                    p.setDeltaMovement(Vec3.ZERO);
                    helper.assertTrue(GliderGusts.soar(p) && p.getDeltaMovement().y == GliderGusts.SOAR_LIFT,
                            "removing the roof did not restore lift");
                })
                .thenSucceed();
    }
}
