package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Evoker;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Barks (#3321; docs/dialogue/README.md § Barks): an evoker has lines for sighting a player and for falling under
 * half health, says its sighting once a fight (taking the same player as its target again says nothing new), and says
 * its half-health line the blow that crosses the line and never again.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BarksGameTest {
    private BarksGameTest() {}

    private static CompoundTag said(Evoker evoker) {
        return evoker.getPersistentData().getCompound(Barks.SAID);
    }

    @GameTest(template = "empty")
    public static void aSightingIsSaidOnceAFight(GameTestHelper helper) {
        Evoker evoker = helper.spawnWithNoFreeWill(EntityType.EVOKER, new BlockPos(1, 2, 1));
        ServerPlayer p = MockPlayers.join(helper, "bark_sighted");
        try {
            p.moveTo(evoker.position().add(2, 0, 0));
            if (Barks.lines(evoker, "sighted").isEmpty()) { helper.fail("the evoker's barks did not load"); return; }
            if (said(evoker).contains("sighted")) { helper.fail("it has said its sighting before seeing anyone"); return; }
            evoker.setTarget(p);
            if (!said(evoker).contains("sighted")) { helper.fail("taking a player as its target said nothing"); return; }
            long first = said(evoker).getLong("sighted");
            // The same fight: it loses them and finds them again, and the stamp of its one sighting stands.
            CompoundTag kept = said(evoker);
            kept.putLong("sighted", first - 1);   // a tick earlier, so a second saying would show as a newer stamp
            evoker.getPersistentData().put(Barks.SAID, kept);
            evoker.setTarget(null);
            evoker.setTarget(p);
            if (said(evoker).getLong("sighted") != first - 1) { helper.fail("the sighting was said twice in one fight"); return; }
            // A new fight, long after: it is said again.
            kept = said(evoker);
            kept.putLong("sighted", first - Barks.SIGHTED_AGAIN - 1);
            evoker.getPersistentData().put(Barks.SAID, kept);
            evoker.setTarget(null);
            evoker.setTarget(p);
            if (said(evoker).getLong("sighted") < first) { helper.fail("a new fight should say the sighting again"); return; }
            helper.succeed();
        } finally {
            evoker.discard();
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty")
    public static void fallingUnderHalfIsSaidOnTheBlowThatCrossesIt(GameTestHelper helper) {
        Evoker evoker = helper.spawnWithNoFreeWill(EntityType.EVOKER, new BlockPos(1, 2, 1));
        if (Barks.lines(evoker, "below_50").isEmpty()) { helper.fail("the evoker has no half-health line"); return; }
        float max = evoker.getMaxHealth();
        evoker.hurt(helper.getLevel().damageSources().generic(), max * 0.25F);
        if (said(evoker).getBoolean("below_50")) { helper.fail("said at three quarters health"); return; }
        evoker.invulnerableTime = 0;
        evoker.hurt(helper.getLevel().damageSources().generic(), max * 0.35F);
        if (evoker.getHealth() > max * 0.5F) { helper.fail("the second blow did not take it under half: " + evoker.getHealth()); return; }
        if (!said(evoker).getBoolean("below_50")) { helper.fail("crossing half health said nothing"); return; }
        // Healed and struck under half again: the line was said once and is not said again.
        evoker.setHealth(max);
        evoker.invulnerableTime = 0;
        evoker.hurt(helper.getLevel().damageSources().generic(), max * 0.6F);
        if (!said(evoker).getBoolean("below_50")) { helper.fail("the said mark was lost"); return; }
        if (!Barks.bark(evoker, "below_50")) { helper.fail("a fight may still ask for the line by name"); return; }
        evoker.discard();
        helper.succeed();
    }
}
