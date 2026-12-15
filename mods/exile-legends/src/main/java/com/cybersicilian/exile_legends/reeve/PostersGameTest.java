package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.BountyRules;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidLeader;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wanted posters pay (#1501; Ian, 2026-12-14): the board's card on a raid leader who got away twice offers the bounty
 * for two escapes; when the leader is ended the town pays it to the hunter from its treasury, coin for coin; and a
 * hunter with Retainer is paid a week later, once, while no leader of the town is at large, and never without the perk.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PostersGameTest {
    private PostersGameTest() {}

    @GameTest(template = "empty")
    public static void aClearedPosterPaysFromTheTreasuryAndARetainerFollows(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData.Town town = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Posterwick");
        Settlement s = town.settlement;
        s.tier = Tier.VILLAGE;
        s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.market.addTreasury(1000 - s.market.treasury());
        RaidData raids = RaidData.get(server);
        RaidLeader grask = new RaidLeader(UUID.randomUUID(), "Grask", s.id, s.name);
        grask.raidsLed = 2;
        grask.escape(town.center.getX() + 300, town.center.getZ());
        raids.leaders.put(grask.id, grask);
        ReeveData data = ReeveData.get(server);
        ServerPlayer hunter = MockPlayers.join(h, "poster_hunter");
        String key = Posters.key(s.id, Characters.id(hunter));
        String wrong = null;
        try {
            long offered = Posters.offered(grask), purse = Purse.balance(hunter), treasury = s.market.treasury();
            long day = Towns.day(server);
            if (!LairAsks.stands(grask) || LairAsks.open(server, s).isEmpty()) wrong = "no poster stands for a leader who got away";
            else if (offered != BountyRules.posted(2) || offered <= BountyRules.BASE_COPPER) wrong = "two escapes should raise the bounty, offered " + offered;
            if (wrong == null) {
                grask.die();
                LairAsks.ended(server, grask, true, List.of(hunter));
                wrong = Purse.balance(hunter) != purse + offered ? "the hunter should be paid " + offered + ", got " + (Purse.balance(hunter) - purse)
                        : s.market.treasury() != treasury - offered ? "the treasury should pay the bounty, coin for coin"
                        : data.postersCleared.getOrDefault(key, 0) != 1 ? "the town does not remember who cleared its poster" : null;
            }
            if (wrong == null) {
                long before = Purse.balance(hunter);
                wrong = Posters.retain(server, s, day + BountyRules.RETAINER_DAYS) != 0 || Purse.balance(hunter) != before
                        ? "a retainer was paid without the perk" : null;
            }
            if (wrong == null) {
                MockPlayers.trained(hunter, hunter.blockPosition(), Skill.named(Posters.SKILL), 90, Posters.RETAINER);
                long before = Purse.balance(hunter);
                wrong = Posters.retain(server, s, day + BountyRules.RETAINER_DAYS - 1) != 0 ? "the retainer came before the week was out"
                        : Posters.retain(server, s, day + BountyRules.RETAINER_DAYS) != BountyRules.RETAINER_COPPER ? "no retainer a week after the poster"
                        : Purse.balance(hunter) != before + BountyRules.RETAINER_COPPER ? "the retainer did not reach the purse"
                        : Posters.retain(server, s, day + BountyRules.RETAINER_DAYS) != 0 ? "the same week's retainer was paid twice" : null;
            }
        } finally {
            raids.leaders.remove(grask.id);
            data.postersCleared.remove(key);
            data.retainerPaid.remove(key);
            MockPlayers.leave(hunter);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
