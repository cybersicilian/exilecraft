package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ManagementGameTest {
    private ManagementGameTest() {}

    private static List<Talk.Option> show(ServerPlayer p, TownspersonEntity speaker) {
        var options = new ArrayList<Talk.Option>();
        ManagementTalk.options(p, speaker, options);
        Talk.open(p, speaker, Component.literal("Work"), options);
        return options;
    }

    private static void clean(ServerPlayer p, RoomOffersGameTest.Folk... towns) {
        for (var f : towns) {
            f.body().discard();
            SettlementData.get(p.getServer()).forget(f.town().settlement.id);
        }
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void encouragementWaitsForAWorkerAndAnInjury(GameTestHelper h) {
        var job=TownShopGameTest.shop(h,"herder");
        var worker=job.entity();
        var p=com.cybersicilian.exile_core.api.MockPlayers.join(h,"shift_lead");
        try {
            com.cybersicilian.exile_core.api.MockPlayers.trained(p,worker.blockPosition(),
                    com.cybersicilian.exile.rules.Skill.require("middle_management"),99,
                    "middle_management.team_building","middle_management.casual_friday");
            var person=job.person();
            person.needs.work=45;
            person.profession=null;
            com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.encourage(p,worker);
            h.assertTrue(person.needs.work==45,"unassigned resident");
            person.profession="herder";
            worker.setHealth(worker.getMaxHealth());
            com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.encourage(p,worker);
            var healing=net.minecraft.world.effect.MobEffects.REGENERATION;
            h.assertTrue(person.needs.work==55 && !worker.hasEffect(healing),"work improved without spending the heal");
            worker.setHealth(worker.getMaxHealth()-2);
            com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.encourage(p,worker);
            h.assertTrue(person.needs.work==55 && worker.hasEffect(healing),"injured worker receives the weekly heal");
            worker.removeEffect(healing);
            com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.encourage(p,worker);
            h.assertTrue(!worker.hasEffect(healing),"no repeat in one week");
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(p);
            worker.discard();
            SettlementData.get(h.getLevel().getServer()).forget(job.town().settlement.id);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void aRallyLiftsWorkersOnceWithoutFillingTheirStomachs(GameTestHelper h) {
        var at = h.absolutePos(new BlockPos(2, 1, 2));
        var p = MockPlayers.join(h, "Speaker");
        var a = RoomOffersGameTest.folk(h, at.east(), "Sawmill");
        var b = RoomOffersGameTest.folk(h, at.west(), "Orchard");
        var idle = RoomOffersGameTest.folk(h, at.south(), "Well");
        try {
            p.moveTo(at.getCenter());
            a.person().profession = "builder";
            b.person().profession = "farmer";
            var needs = a.person().needs;
            var before = needs.mood();
            double hunger = needs.food, idleBefore = idle.person().needs.mood();
            h.assertTrue(show(p, a.body()).isEmpty(), "speech available without the perk");
            ExileXp.of(p).progress().restorePerk("middle_management.pep_rally");
            var choice = show(p, a.body()).getFirst();
            h.assertTrue(needs.mood() == before, "preview delivered a speech");
            ManagementTalk.answer(p, a.body(), choice.id());
            double first = needs.mood();
            h.assertTrue(first > before && b.person().needs.mood() > before && hunger == needs.food
                    && idleBefore == idle.person().needs.mood(), "wrong listener or need");
            ManagementTalk.answer(p, a.body(), choice.id());
            h.assertTrue(needs.mood() == first && ManagementTalk.rally(p, true) == 0
                    && SettlementData.loadPerson(SettlementData.savePerson(a.person())).needs.mood() == first,
                    "speech replayed or save lost the effect");
        } finally {
            clean(p, a, b, idle);
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aReferencePaysOneWageWithoutTakingAnExistingJob(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new BlockPos(2, 1, 2));
        var p = MockPlayers.join(h, "Foreman");
        var desk = RoomOffersGameTest.folk(h, at.east(), "Yard");
        var away = RoomOffersGameTest.folk(h, at.west(), "Mill");
        try {
            p.moveTo(at.getCenter());
            var id = Characters.id(p);
            away.body().setNoAi(false);
            desk.town().charteredBy = id;
            var person = away.person();
            person.profession = "builder";
            var hand = away.body();
            var speaker = desk.body();
            desk.town().settlement.hire(desk.person(), at.asLong(), level.dimension().location().toString(), id, Payroll.today(level));
            ExileXp.of(p).progress().restorePerk("middle_management.hostile_takeover");
            h.assertTrue(show(p, speaker).isEmpty(), "revealed a stranger");
            person.relationships.put(id, 20);
            long wealth = person.purse, treasury = away.town().settlement.market.treasury();
            long wage = Payroll.dayWage(p, hand).orElseThrow().wage();
            var first = show(p, speaker).getFirst();
            ManagementTalk.answer(p, speaker, first.id());
            h.assertTrue(Payroll.contract(level, hand).isEmpty() && person.purse == wealth, "unfunded offer accepted");
            Purse.add(p, wage);
            var pinned = show(p, speaker).getFirst();
            away.town().settlement.jobs.pin(person.id, "builder");
            ManagementTalk.answer(p, speaker, pinned.id());
            h.assertTrue(Purse.balance(p) == wage && person.purse == wealth && Payroll.contract(level, hand).isEmpty()
                    && show(p, speaker).isEmpty(), "a new pin did not block a stale quote and a fresh one");
            away.town().settlement.jobs.pin(person.id, null);
            var stale = show(p, speaker).getFirst();
            away.town().settlement.hire(person, at.asLong(), level.dimension().location().toString(), id, Payroll.today(level));
            ManagementTalk.answer(p, speaker, stale.id());
            h.assertTrue(Purse.balance(p) == wage && person.employed() && Payroll.contract(level, hand).isEmpty(),
                    "stole a live station worker");
            away.town().settlement.release(person);
            var fresh = show(p, speaker).getFirst();
            ManagementTalk.answer(p, speaker, fresh.id());
            var hired = Payroll.contract(level, hand).orElseThrow();
            ManagementTalk.answer(p, speaker, fresh.id());
            h.assertTrue(hired.employer().equals(id) && Absences.away(away.town().settlement, person)
                    && Payroll.contract(level, hand).orElseThrow().equals(hired)
                    && Purse.balance(p) == 0 && person.purse == wealth + wage && person.relationship(id) == 20
                    && away.town().settlement.market.treasury() == treasury && away.town().settlement.person(person.id).isPresent(),
                    "wrong hire, duplicate pay, treasury withdrawal, grudge or migration");
            h.assertTrue(Payroll.releaseHand(p, hand) && !Absences.away(away.town().settlement, person)
                    && Payroll.contract(level, hand).isEmpty() && person.purse == wealth + wage,
                    "release held the worker away or reversed an earned wage");
        } finally {
            Payroll.releaseHand(p, away.body());
            clean(p, desk, away);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
