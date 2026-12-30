package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyData;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FightUses;
import com.cybersicilian.exile_core.skills.SocialFieldPerks;
import com.cybersicilian.exile_core.skills.WardBonds;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StandResolutionGameTest {
    private StandResolutionGameTest() {}

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "rescue_trial")
    public static void expiredStandCannotSpendPartyRescues(GameTestHelper h) {
        finish(h, false);
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "rescue_trial")
    public static void leavingMidStandCannotSpendAshenOrAegis(GameTestHelper h) {
        finish(h, true);
    }

    private static void finish(GameTestHelper h, boolean leaving) {
        var p = CreatureFeatVerbsGameTest.player(h, leaving ? "StandExit" : "StandEnd", new BlockPos(2,2,2), "last_stand");
        var q = CreatureFeatVerbsGameTest.player(h, leaving ? "ExitWard" : "EndWard", new BlockPos(3,2,2));
        MockPlayers.check(h, List.of(p,q), () -> {
            var verbs = new BoonVerbs();
            var first = new LivingDeathEvent(p, p.damageSources().fall());
            verbs.onDying(first);
            if (!first.isCanceled() || !BoonVerbs.pendingStand(p)) return "the initial fall did not start a stand";
            var stat = Stats.CUSTOM.get(Stats.DEATHS);
            int before = p.getStats().getValue(stat);
            float allyHealth = q.getHealth();
            int[] hits = {0}, deaths = {0};
            Consumer<LivingIncomingDamageEvent> hit = e -> {
                if (e.getEntity() == p || e.getEntity() == q) hits[0]++;
            };
            Consumer<LivingDeathEvent> death = e -> {
                if (e.getEntity() == p && !e.isCanceled()) deaths[0]++;
            };
            CompanyGameTest.party(p,q);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, hit);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingDeathEvent.class, death);
            try {
                ExileSkills.progress(p).restorePerk(SocialFieldPerks.NEVER_ALONE);
                ExileSkills.progress(q).restorePerk(WardBonds.REKINDLE);
                long now = p.level().getGameTime();
                if (leaving) {
                    AlchemyEffects.data(p).activate(new AlchemyData.Active("ashen", "flask", 1, 1, now+400, false, false));
                    p.getPersistentData().putLong("exile_aegis_until", now+400);
                    p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                    verbs.onLogout(new PlayerEvent.PlayerLoggedOutEvent(p));
                } else {
                    BoonVerbs.kept(p).putLong(BoonVerbs.STAND_UNTIL, now);
                    verbs.onTick(new PlayerTickEvent.Post(p));
                }
                verbs.onLogout(new PlayerEvent.PlayerLoggedOutEvent(p));
                if (p.isAlive() || BoonVerbs.pendingStand(p) || deaths[0] != 1 || p.getStats().getValue(stat) != before+1)
                    return "a failed stand must produce exactly one terminal death";
                if (hits[0] != 0 || !q.isAlive() || q.getHealth() != allyHealth) return "the terminal outcome caused a new hit";
                if (NicheActs.memo(p).contains("never_alone") || !FightUses.spend(q, WardBonds.REKINDLE))
                    return "a party rescue was consumed";
                if (leaving && (AlchemyEffects.level(p, "ashen") != 1 || p.getPersistentData().getLong("exile_aegis_until") != now+400))
                    return "a fresh flask or ward was consumed";
                return null;
            } finally {
                NeoForge.EVENT_BUS.unregister(death);
                NeoForge.EVENT_BUS.unregister(hit);
                CompanyGameTest.part(p,q);
            }
        });
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "rescue_trial")
    public static void partyRescuesStillWorkOnAnOrdinaryBlow(GameTestHelper h) {
        var p = CreatureFeatVerbsGameTest.player(h, "FriendDown", new BlockPos(2,2,2));
        var q = CreatureFeatVerbsGameTest.player(h, "FriendNear", new BlockPos(3,2,2));
        MockPlayers.check(h, List.of(p,q), () -> {
            CompanyGameTest.party(p,q);
            try {
                ExileSkills.progress(p).restorePerk(SocialFieldPerks.NEVER_ALONE);
                var first = NeoForge.EVENT_BUS.post(new LivingDeathEvent(p, p.damageSources().generic()));
                if (!first.isCanceled() || !NicheActs.memo(p).contains("never_alone")) return "Never Alone did not rescue";
                ExileSkills.progress(q).restorePerk(WardBonds.REKINDLE);
                var next = NeoForge.EVENT_BUS.post(new LivingDeathEvent(p, p.damageSources().generic()));
                if (!next.isCanceled() || FightUses.spend(q, WardBonds.REKINDLE)) return "Rekindle did not rescue";
                return null;
            } finally {
                CompanyGameTest.part(p,q);
            }
        });
    }
}
