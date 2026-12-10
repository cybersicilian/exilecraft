package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.GummedModifier.Coat;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Gummed (#2732): four coated hits only coat; the fifth within the window roots the mob, then it rests for the
 * cooldown; hits spread past the window start the count again; a boss (the Wither) is slowed, not rooted. Both
 * vanilla bosses refuse every effect ({@code addEffect} returns false), so the boss's slow is read from
 * {@link GummedModifier#pin}, the effect the coat gives, not from the Wither (#2920).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GummedGameTest {
    private GummedGameTest() {
    }

    @GameTest(template = "empty")
    public static void theFifthHitPins(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        long t = 1000;
        for (int i = 0; i < GummedModifier.HITS - 1; i++) {
            helper.assertTrue(GummedModifier.coat(zombie, t + i) == Coat.COATED, "hit " + (i + 1) + " pinned early");
        }
        helper.assertTrue(GummedModifier.coat(zombie, t + 4) == Coat.ROOTED, "the fifth hit did not root");
        MobEffectInstance slow = zombie.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        helper.assertTrue(slow != null && slow.getAmplifier() >= 6, "no root on the zombie: " + slow);
        helper.assertTrue(GummedModifier.coat(zombie, t + 10) == Coat.RESTING, "it pinned again inside the cooldown");

        long later = t + 4 + GummedModifier.COOLDOWN;
        for (int i = 0; i < GummedModifier.HITS - 1; i++) GummedModifier.coat(zombie, later + i * (GummedModifier.WINDOW + 1));
        helper.assertTrue(GummedModifier.coat(zombie, later + 4L * (GummedModifier.WINDOW + 1)) == Coat.COATED,
                "hits spread past the window still pinned");

        WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new BlockPos(3, 2, 3));
        for (int i = 0; i < GummedModifier.HITS - 1; i++) GummedModifier.coat(wither, t + i);
        helper.assertTrue(GummedModifier.coat(wither, t + 4) == Coat.SLOWED, "a boss was not slowed instead");
        MobEffectInstance bossSlow = GummedModifier.pin(true);
        helper.assertTrue(bossSlow.is(MobEffects.MOVEMENT_SLOWDOWN) && bossSlow.getAmplifier() == 1
                && bossSlow.getDuration() == GummedModifier.BOSS_SLOW, "the boss's slow is " + bossSlow);
        wither.discard();
        helper.succeed();
    }
}
