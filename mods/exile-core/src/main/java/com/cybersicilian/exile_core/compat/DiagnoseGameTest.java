package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Engineering's diagnose unlock (#1267): a wrench reads machines from Engineering 60, not before, and not with an empty
 * hand. With Create loaded, Create's goggles check agrees ({@link com.cybersicilian.exile_core.wiring.WornReveal}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DiagnoseGameTest {
    private DiagnoseGameTest() {}

    @GameTest(template = "empty")
    public static void aWrenchDiagnosesFromEngineeringSixty(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "eng_diag");
        try {
            var wrench = BuiltInRegistries.ITEM.getTag(Tags.Items.TOOLS_WRENCH).flatMap(t -> t.stream().findFirst());
            wrench.ifPresent(w -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(w)));
            helper.assertFalse(Diagnose.reads(p), "a wrench diagnoses below Engineering 60");
            ExileXp.of(p).progress().addXp(Skill.ENGINEERING, XpCurve.xpForLevel(Diagnose.LEVEL));
            helper.assertTrue(Diagnose.skilled(p), "Engineering 60 does not give diagnose");
            if (wrench.isPresent()) {
                helper.assertTrue(Diagnose.reads(p), "a wrench at Engineering 60 does not diagnose");
                helper.assertTrue(!ModList.get().isLoaded(ExileCompat.CREATE) || com.cybersicilian.exile_core.wiring.WornReveal.wearing(p),
                        "Create's goggles check ignores the diagnosing wrench");
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                helper.assertFalse(Diagnose.reads(p), "an empty hand diagnoses");
            }
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
