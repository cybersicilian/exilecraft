package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest verifying Draconic Tinkers modifier curves and rules (Shielded, Undying, Linked, #3245). */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class DraconicModifiersGameTest {
    private DraconicModifiersGameTest() {}

    @GameTest(template = "empty")
    public static void draconicModifierCurvesScaleByTier(GameTestHelper h) {
        h.assertTrue(DraconicModifiers.maxShield(0) == 0.0F, "no Shielded gives 0 shield");
        h.assertTrue(DraconicModifiers.maxShield(1) == 20.0F, "Wyvern Shielded L1 gives 20 shield");
        h.assertTrue(DraconicModifiers.maxShield(3) > DraconicModifiers.maxShield(2), "Chaotic scales past Draconic");
        h.assertTrue(DraconicModifiers.maxShield(12) == 80.0F, "shield pool caps at 80");

        h.assertTrue(DraconicModifiers.undyingCooldownTicks(1) == 6_000L, "Wyvern Undying 5m cooldown");
        h.assertTrue(DraconicModifiers.undyingCooldownTicks(2) == 3_600L, "Draconic Undying 3m cooldown");
        h.assertTrue(DraconicModifiers.undyingCooldownTicks(3) == 1_800L, "Chaotic Undying 90s cooldown");

        h.assertTrue(DraconicModifiers.linkRange(1) == 128.0, "Wyvern Linked 128 blocks");
        h.assertTrue(DraconicModifiers.linkRange(2) == 512.0, "Draconic Linked 512 blocks");
        h.assertTrue(Double.isInfinite(DraconicModifiers.linkRange(3)), "Chaotic Linked unlimited/cross-dim");
        h.succeed();
    }
}
