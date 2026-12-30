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
import com.cybersicilian.exile_core.skills.ExileSkills;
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

    private static Poster note(String id, Poster.Kind kind, boolean taken) {
        var label = net.minecraft.network.chat.Component.literal(id);
        var empty = net.minecraft.world.item.ItemStack.EMPTY;
        return new Poster(id, kind, label, label, label, label, empty, empty, "", 1, 1, 0, taken, true);
    }

    @GameTest(template = "empty")
    public static void aFullBoardKeepsThePriceAndReservedJobs(GameTestHelper h) {
        var full = note("build|price", Poster.Kind.BUILD, false);
        var half = note("build|price|half", Poster.Kind.BUILD, false);
        var claimed = note("taken", Poster.Kind.NEED, true);
        var last = note("town", Poster.Kind.NOTICE, false);
        for (boolean before : new boolean[]{true, false}) {
            var board = new java.util.ArrayList<>(java.util.Collections.nCopies(NoticePayloads.MOST - 2, claimed));
            board.add(before ? last : full);
            board.add(before ? full : last);
            NoticeBoard.insertOption(board, board.indexOf(full), half);
            h.assertTrue(board.size() == NoticePayloads.MOST && !board.contains(last)
                    && board.indexOf(half) == board.indexOf(full) + 1 && board.contains(full)
                    && java.util.Collections.frequency(board, claimed) == NoticePayloads.MOST - 2,
                    "board hid a price, displaced a claim or exceeded capacity");
            NoticeBoard.insertOption(board, board.indexOf(full), half);
            h.assertTrue(board.size() == NoticePayloads.MOST && java.util.Collections.frequency(board, half) == 1,
                    "a second option displaced a protected order");
        }
        for (boolean old : new boolean[]{true, false}) {
            h.assertFalse(NoticePayloads.transfer(half.id(), true, true, old), "inspection sold half a load");
            h.assertTrue(NoticePayloads.transfer(half.id(), true, false, old), "explicit half sale not available");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aCrouchedReadDoesNotCommitGoods(GameTestHelper h) {
        for (boolean old : new boolean[] {false, true}) {
            for (boolean ready : new boolean[]{false,true}) {
                String haul=com.cybersicilian.exile_commons.world.TownWaste.HAUL;
                h.assertTrue(NoticePayloads.transfer(haul,ready,false,old), "primary action collects the load or its pay");
                h.assertFalse(NoticePayloads.transfer(haul,ready,true,old), "inspection must not collect anything");
            }
            h.assertTrue(NoticePayloads.transfer("errand|id|route", false, false, old), "shipment use loads goods");
            h.assertFalse(NoticePayloads.transfer("errand|id|route", false, true, old), "inspection withdrew cargo");
            h.assertTrue(NoticePayloads.transfer("build|id", true, false, old), "sale of a funded load");
            h.assertFalse(NoticePayloads.transfer("build|id", false, false, old), "cannot sell an unavailable lot");
            h.assertFalse(NoticePayloads.transfer("build|id", true, true, old), "inspection sold goods");
            h.assertTrue(NoticePayloads.transfer("errand|ordinary", false, true, old) == old,
                    "a normal errand lost its existing action");
        }
        h.succeed();
    }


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

    /**
     * The poster's verbs (#1501). Wanted Poster: only a hunter with the perk is handed the sheet, once, and it names
     * its leader. Ask Around: the leader's own town saw which way it went. Most Wanted: a leader three times away is
     * on another town's board for a master alone. Bring Them In: a rope binds it only once beaten, once; handed to
     * the watch it pays double from the treasury, its raiding is over and its body is gone.
     */
    @GameTest(template = "empty")
    public static void aPosterIsHeldAskedAboutAndItsLeaderBroughtInAlive(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData towns = SettlementData.get(server);
        SettlementData.Town town = towns.found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Ropewick");
        SettlementData.Town other = towns.found(level, h.absolutePos(new BlockPos(3, 2, 3)), "Farwick");
        for (SettlementData.Town t : List.of(town, other)) {
            t.settlement.tier = Tier.VILLAGE;
            t.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        }
        Settlement s = town.settlement;
        s.market.addTreasury(5000 - s.market.treasury());
        RaidData raids = RaidData.get(server);
        RaidLeader vosk = new RaidLeader(UUID.randomUUID(), "Vosk", s.id, s.name);
        vosk.raidsLed = 40;   // away oftener than any other test's leader: the most wanted
        vosk.escape(town.center.getX() - 300, town.center.getZ());
        vosk.seen(new RaidLeader.Sighting(town.dimension, town.center.getX() + 30, town.center.getY(),
                town.center.getZ(), 4), s.id);
        h.assertTrue(Posters.asked(town, vosk, 11).equals(net.minecraft.network.chat.Component.translatable(
                "exile_legends.poster.unseen")), "Old reports must expire");
        net.minecraft.world.entity.monster.Zombie body = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        raids.leaders.put(vosk.id, vosk);
        raids.leaderEntities.put(vosk.id, body.getUUID());
        ReeveData data = ReeveData.get(server);
        ServerPlayer hunter = MockPlayers.join(h, "rope_hunter");
        String key = Posters.key(s.id, Characters.id(hunter));
        String wrong = null;
        try {
            hunter.getInventory().clearContent();
            if (Posters.hand(hunter, vosk)) wrong = "a poster was handed to a hunter without Wanted Poster";
            MockPlayers.trained(hunter, body.blockPosition(), Skill.named(Posters.SKILL), 45, Posters.WANTED_POSTER, Posters.ASK_AROUND);
            if (wrong == null) {
                wrong = !Posters.hand(hunter, vosk) ? "no poster handed to a hunter with Wanted Poster"
                        : Posters.hand(hunter, vosk) ? "a second poster for the same leader"
                        : Posters.posterOf(server, hunter.getInventory().getItem(0)).filter(l -> l == vosk).isEmpty() ? "the sheet does not name its leader"
                        : !Posters.asked(town, vosk, 5).equals(net.minecraft.network.chat.Component.translatable("exile_legends.poster.seen", "east"))
                                ? "its own town should say it made off to the east"
                        : LairAsks.mostWanted(server).filter(l -> l == vosk).isEmpty() ? "the leader away oftenest is not the most wanted"
                        : !LairAsks.posted(server, s, hunter, vosk) ? "its own town's board does not carry its poster"
                        : LairAsks.posted(server, other.settlement, hunter, vosk) ? "another town's board gave the most wanted to a journeyman" : null;
            }
            if (wrong == null) {
                wrong = BringIn.bind(hunter, body, vosk) ? "a rope bound a leader with all its fight in it" : null;
                body.setHealth(body.getMaxHealth() * 0.2f);
                if (wrong == null) {
                    wrong = !BringIn.bind(hunter, body, vosk) ? "a rope did not bind a beaten leader"
                            : !BringIn.bound(body) || body.getLeashHolder() != hunter ? "the bound leader is not on the hunter's rope"
                            : BringIn.bind(hunter, body, vosk) ? "bound twice" : null;
                }
            }
            if (wrong == null) {
                long purse = Purse.balance(hunter), treasury = s.market.treasury();
                // Double the poster, then the hunter's own bounty_coin bonus on their share, as for a kill
                // (Posters.pay; BountyRules.pays): at 45 this hunter is paid more than the bare double.
                long doubled = BountyRules.posted(vosk.raidsLed, true);
                double bonus = ExileSkills.bonus(hunter, Posters.BOUNTY_COIN);
                long alive = BountyRules.pays(doubled, bonus, treasury);
                BringIn.handOver(level, hunter, body, vosk, null);
                wrong = doubled != 2 * Posters.offered(vosk) ? "alive should double the poster's " + Posters.offered(vosk) + ", doubled to " + doubled
                        : Purse.balance(hunter) != purse + alive ? "alive should pay " + alive + " (twice the poster, " + doubled
                                + ", raised by a bounty_coin bonus of " + bonus + "), paid " + (Purse.balance(hunter) - purse)
                        : s.market.treasury() != treasury - alive ? "the treasury should pay the doubled bounty"
                        : vosk.status != RaidLeader.Status.DEAD ? "handed over, the leader's raiding is not over"
                        : body.isAlive() ? "handed over, the body still stands"
                        : raids.leaderEntities.containsKey(vosk.id) ? "the raid save still names the body"
                        : !Posters.asked(town, vosk, 5).equals(net.minecraft.network.chat.Component.translatable("exile_legends.poster.done"))
                                ? "asked about a leader brought in, the town should say it is done for" : null;
            }
            if (wrong == null) {
                MockPlayers.trained(hunter, hunter.blockPosition(), Skill.named(Posters.SKILL), 99);
                vosk.status = RaidLeader.Status.ESCAPED;   // at large again, to read the master's board
                wrong = !LairAsks.posted(server, other.settlement, hunter, vosk) ? "a master should find the most wanted on any town's board" : null;
            }
        } finally {
            raids.leaders.remove(vosk.id);
            raids.leaderEntities.remove(vosk.id);
            data.postersCleared.remove(key);
            data.retainerPaid.remove(key);
            data.lairTakers.remove(LairAsks.id(vosk));
            if (body.isAlive()) body.discard();
            MockPlayers.leave(hunter);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
