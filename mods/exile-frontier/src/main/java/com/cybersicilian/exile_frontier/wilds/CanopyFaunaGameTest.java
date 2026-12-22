package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Direct checks of the canopy fauna's grasp and accumulating thorns (#3523). */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CanopyFaunaGameTest {
    private CanopyFaunaGameTest() {}

    @GameTest(template = "empty", batch = "canopy_grasp")
    public static void stranglerReleasesItsPrey(GameTestHelper helper) {
        StranglerEntity vine = CanopyFauna.STRANGLER.get().create(helper.getLevel());
        helper.assertTrue(vine != null, "could not create Strangler");
        ServerPlayer prey = MockPlayers.join(helper, "canopy_grasp");
        TestEnd.then(helper, () -> { vine.discard(); MockPlayers.leave(prey); });
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        vine.moveTo(at.x, at.y + 3, at.z, 0, 0);
        prey.moveTo(at.x, at.y, at.z, 0, 0);
        helper.getLevel().addFreshEntity(vine);
        vine.seize(prey);
        helper.assertTrue(vine.holding(), "Strangler did not seize its prey");
        vine.release();
        helper.assertTrue(!vine.holding(), "Strangler did not release its prey");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "canopy_thorns")
    public static void thirdThornDropsTheHeldStack(GameTestHelper helper) {
        ThornPiperEntity piper = CanopyFauna.THORN_PIPER.get().create(helper.getLevel());
        helper.assertTrue(piper != null, "could not create Thorn Piper");
        ServerPlayer prey = MockPlayers.join(helper, "canopy_thorns");
        TestEnd.then(helper, () -> { piper.discard(); MockPlayers.leave(prey); });
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        piper.moveTo(at.x, at.y, at.z, 0, 0);
        prey.moveTo(at.x + 1, at.y, at.z, 0, 0);
        helper.getLevel().addFreshEntity(piper);
        prey.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK, 2));
        helper.assertTrue(piper.prick(prey) == 1, "first thorn was not level one");
        helper.assertTrue(piper.prick(prey) == 2, "second thorn was not level two");
        helper.assertTrue(!prey.getMainHandItem().isEmpty(), "stack fell before the third thorn");
        helper.assertTrue(piper.prick(prey) == 3, "third thorn was not level three");
        helper.assertTrue(prey.getEffect(MobEffects.MOVEMENT_SLOWDOWN) != null, "thorns did not slow prey");
        helper.assertTrue(prey.getMainHandItem().isEmpty(), "third thorn did not drop the held stack");
        helper.succeed();
    }
}
