package com.cybersicilian.exile_legends.realm.law;

import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A court's bounty hunters (docs/crime/realm.md): a band whose court is unknown goes home; killing one is a crime. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HunterGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private HunterGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHunterOfAnUnknownCourtGoesHome(GameTestHelper h) {
        BountyHunterEntity hunter = HunterInit.HUNTER.get().spawn(h.getLevel(), h.absolutePos(AT), MobSpawnType.COMMAND);
        if (hunter == null) {
            h.fail("no hunter spawned");
            return;
        }
        hunter.hunt(UUID.randomUUID(), UUID.randomUUID());
        h.succeedWhen(() -> h.assertTrue(hunter.isRemoved(), "a hunter of a court nobody knows kept on"));
    }

    @GameTest(template = "empty")
    public static void killingAHunterRaisesTheWarrant(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = MockPlayers.join(h, "hunter_killer");
        UUID who = Characters.id(p);
        Courts.Court court = new Courts.Court(UUID.randomUUID(), Component.literal("the Barony of Tests"), 1, Optional.empty());
        Hunters.know(court);
        BountyHunterEntity hunter = HunterInit.HUNTER.get().spawn(level, h.absolutePos(AT), MobSpawnType.COMMAND);
        String wrong = null;
        if (hunter == null) wrong = "no hunter spawned";
        else {
            hunter.hunt(court.id(), who);
            Hunters.death(new LivingDeathEvent(hunter, level.damageSources().playerAttack(p)));
            int w = Law.warrant(level, court.id(), who);
            if (w != RealmLaw.HUNTER_KILLED) wrong = "killing a hunter left a warrant of " + w;
            hunter.discard();
        }
        MockPlayers.leave(p);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
