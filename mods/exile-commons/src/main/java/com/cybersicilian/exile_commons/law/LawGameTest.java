package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.LawRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The law core (#1427): a seen theft waits as a witness's report and then becomes heat by the town's charter; an
 * unseen one only grudges "a thief"; a silenced witness never carries; two towns' charters weigh one crime apart.
 * The reports go straight to {@link Witnesses#report}, so a test double another mod's test installs as Core's law
 * can't catch them.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LawGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private LawGameTest() {}

    /** A town of two: the victim and a bystander, its temper fixed. */
    private record Scene(SettlementData.Town town, Townsperson victim, Townsperson bystander) {
        UUID id() { return town.settlement.id; }
    }

    private static Scene town(GameTestHelper h, String name, Charter.Temper temper) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), name);
        Townsperson victim = new Townsperson(UUID.randomUUID(), null), bystander = new Townsperson(UUID.randomUUID(), null);
        victim.profession = "farmer";
        town.settlement.people.add(victim);
        town.settlement.people.add(bystander);
        LawData.get(level.getServer()).temper(town.settlement.id, temper);
        return new Scene(town, victim, bystander);
    }

    @GameTest(template = "empty")
    public static void aSeenTheftWaitsThenBecomesHeat(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene s = town(h, "Seen Test", Charter.Temper.FAIR);
        UUID thief = UUID.randomUUID();
        Crime crime = Crime.of(CrimeKind.THEFT, thief, s.victim().id, 600);
        Witnesses.report(level, h.absolutePos(AT), crime, List.of(s.bystander().id));
        List<Law.Pending> waiting = Law.pending(level, s.bystander().id, thief);
        if (waiting.size() != 1) { h.fail("one witness, one report on its way: " + waiting.size()); return; }
        if (!Law.standing(level, s.id(), thief).clean()) { h.fail("no heat until the witness gets there"); return; }
        if (s.bystander().relationship(thief) >= 0) { h.fail("a bystander thinks less of a thief they saw"); return; }
        Witnesses.carry(level.getServer(), waiting.get(0).dueGameTime());
        int heat = Law.standing(level, s.id(), thief).heat();
        if (heat != Heat.of(crime, Charter.of(Charter.Temper.FAIR))) { h.fail("carried, it is the charter's heat: " + heat); return; }
        if (!Law.pendingAgainst(level, thief).isEmpty()) { h.fail("a carried report is off the road"); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anUnseenTheftOnlyGrudgesAThief(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene s = town(h, "Unseen Test", Charter.Temper.FAIR);
        UUID thief = UUID.randomUUID();
        double safety = s.town().settlement.safety;
        Witnesses.report(level, h.absolutePos(AT), Crime.of(CrimeKind.THEFT, thief, s.victim().id, 300), List.of());
        if (!Law.pendingAgainst(level, thief).isEmpty()) { h.fail("nobody saw: nobody carries a report"); return; }
        if (!Law.standing(level, s.id(), thief).clean()) { h.fail("nobody saw: no heat"); return; }
        Integer grudge = s.victim().relationships.get(LawRules.A_THIEF);
        if (grudge == null || grudge >= 0) { h.fail("the owner holds a grudge against a thief: " + grudge); return; }
        if (s.victim().relationships.containsKey(thief)) { h.fail("the owner can't name who did it"); return; }
        if (s.town().settlement.safety >= safety) { h.fail("the town feels less safe"); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSilencedWitnessNeverCarries(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene s = town(h, "Silence Test", Charter.Temper.FAIR);
        UUID thief = UUID.randomUUID();
        Witnesses.report(level, h.absolutePos(AT), Crime.of(CrimeKind.THEFT, thief, s.victim().id, 0),
                List.of(s.bystander().id));
        long due = Law.pendingAgainst(level, thief).get(0).dueGameTime();
        int dropped = Law.silence(level, s.bystander().id, thief, LawEnds.Silence.BRIBED);
        Witnesses.carry(level.getServer(), due);
        if (dropped != 1 || !Law.standing(level, s.id(), thief).clean()) { h.fail("bribed, they never tell: " + dropped); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void losingARoadTrailLeavesAnIdenticalTheft(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene s = town(h,"Road Trail Test",Charter.Temper.FAIR);
        UUID thief = UUID.randomUUID(), witness = s.bystander().id;
        Crime theft = Crime.of(CrimeKind.THEFT,thief,s.victim().id,300);
        Witnesses.report(level,h.absolutePos(AT),theft,List.of(witness));
        UUID earlier = Law.pendingAgainst(level,thief).getFirst().id();
        Witnesses.report(level,h.absolutePos(AT),theft,List.of(witness));
        var road = Law.pendingAgainst(level,thief).stream().map(Law.Pending::id)
                .filter(id -> !id.equals(earlier)).collect(java.util.stream.Collectors.toSet());
        h.assertTrue(road.size() == 1 && Law.loseTrail(level,UUID.randomUUID(),road) == 0
                && Law.loseTrail(level,thief,road) == 1 && Law.loseTrail(level,thief,road) == 0
                && Law.pendingAgainst(level,thief).size() == 1
                && Law.pendingAgainst(level,thief).getFirst().id().equals(earlier),
                "only the new incident against this character lapses");
        Law.loseTrail(level,thief,java.util.Set.of(earlier));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hushOnlyPaysForTheSameIncident(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene s = town(h, "Hush Test", Charter.Temper.FAIR);
        UUID thief = UUID.randomUUID(), first = s.bystander().id, second = s.victim().id;
        Crime theft = Crime.of(CrimeKind.THEFT, thief, second, 300);
        Witnesses.report(level, h.absolutePos(AT), theft, List.of(first, second));
        Witnesses.report(level, h.absolutePos(AT), theft, List.of(second));
        if (Law.witnessesTo(level, first, thief) != 2 || Law.hush(level, first, thief) != 2
                || Law.pendingAgainst(level, thief).size() != 1 || Law.pending(level, second, thief).size() != 1
                || Law.hush(level, first, thief) != 0) {
            h.fail("Only copies of the first incident should go quiet");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoChartersWeighOneCrimeApart(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene strict = town(h, "Strict Test", Charter.Temper.STRICT), lax = town(h, "Lax Test", Charter.Temper.LAX);
        UUID thief = UUID.randomUUID();
        for (Scene s : List.of(strict, lax)) {
            Witnesses.report(level, h.absolutePos(AT), Crime.of(CrimeKind.THEFT, thief, s.victim().id, 0),
                    List.of(s.bystander().id));
            Witnesses.report(level, h.absolutePos(AT), Crime.of(CrimeKind.TRESPASS, thief, s.victim().id, 0),
                    List.of(s.bystander().id));
        }
        long last = Law.pendingAgainst(level, thief).stream().mapToLong(Law.Pending::dueGameTime).max().orElse(0);
        Witnesses.carry(level.getServer(), last);
        int hard = Law.standing(level, strict.id(), thief).heat(), soft = Law.standing(level, lax.id(), thief).heat();
        if (hard <= soft) { h.fail("a strict town weighs theft and trespass harder: " + hard + " vs " + soft); return; }
        if (soft != Heat.of(Crime.of(CrimeKind.THEFT, thief, null, 0), Charter.of(Charter.Temper.LAX))) {
            h.fail("a lax town doesn't count trespass: " + soft);
            return;
        }
        h.succeed();
    }

    /**
     * An empty town is lawless (Ian, 2026-12-14: keep, as coded): with nobody living in it a town's charter counts no
     * crime, whatever temper it was given, so a murder there is no heat; the day someone lives there its own law stands.
     */
    @GameTest(template = "empty")
    public static void anEmptyTownIsLawless(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Empty Test");
        UUID id = town.settlement.id, killer = UUID.randomUUID();
        LawData.get(level.getServer()).temper(id, Charter.Temper.STRICT);
        Crime murder = Crime.of(CrimeKind.MURDER, killer, UUID.randomUUID(), 900);
        if (town.settlement.population() != 0) { h.fail("a new-founded town should have nobody in it"); return; }
        if (Law.charter(level, id).temper() != Charter.Temper.LAWLESS) { h.fail("a town with no residents should be lawless"); return; }
        if (Heat.of(murder, Law.charter(level, id)) != 0) { h.fail("a crime in an empty town should weigh nothing"); return; }
        town.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        if (Law.charter(level, id).temper() != Charter.Temper.STRICT) { h.fail("with a resident, the town's own law stands"); return; }
        if (Heat.of(murder, Law.charter(level, id)) <= 0) { h.fail("a murder in a peopled strict town is heat"); return; }
        h.succeed();
    }

    /**
     * Intimidation's unlocks (#1501): Shakedown (45) has a keeper sell at a third off to whoever shook them down, for
     * the day, once a day; Protection (99) has one keeper pay a week's coin from the town's till when it is come for,
     * and that shop is not shaken down; Make an Example (70) sends the fallen foe's own kind running, and no other.
     */
    @GameTest(template = "empty")
    public static void aKeeperIsShakenDownPaysProtectionAndAPackFleesAnExample(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Scene s = town(h, "Shakedown Test", Charter.Temper.FAIR);
        net.minecraft.server.level.ServerPlayer p = com.cybersicilian.exile_core.api.MockPlayers.join(h, "heavy");
        UUID who = com.cybersicilian.exile_core.character.Characters.id(p);
        com.cybersicilian.exile.rules.Skill skill = com.cybersicilian.exile.rules.Skill.named("intimidation");
        var first = h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, AT.east(2));
        var second = h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, AT.east(3));
        var other = h.spawn(net.minecraft.world.entity.EntityType.SKELETON, AT.east(4));
        String wrong = null;
        try {
            if (CrimePerks.canShake(p, s.victim()) || CrimePerks.example(p, first) != 0) wrong = "below the levels nothing is unlocked";
            com.cybersicilian.exile_core.api.MockPlayers.trained(p, p.blockPosition(), skill, 70);
            if (wrong == null && CrimePerks.canShake(p, s.bystander())) wrong = "someone with no trade keeps no shop to shake down";
            if (wrong == null && !CrimePerks.shake(p, s.victim())) wrong = "at Intimidation 45 a keeper is shaken down";
            if (wrong == null && Math.abs(CrimePerks.shakenPrice(level, s.victim().id, who, 1.2) - 0.8) > 1e-6) {
                wrong = "a shaken keeper sells at a third off";
            }
            if (wrong == null && CrimePerks.shakenPrice(level, s.victim().id, UUID.randomUUID(), 1.2) != 1.2) {
                wrong = "only the one who shook them down pays less";
            }
            if (wrong == null && CrimePerks.shake(p, s.victim())) wrong = "once a day";
            if (wrong == null && CrimePerks.example(p, first) != 1) wrong = "the fallen zombie's one fellow runs, and the skeleton does not";
            if (wrong == null && CrimePerks.canProtect(p, s.victim())) wrong = "Protection waits for Intimidation 99";
            com.cybersicilian.exile_core.api.MockPlayers.trained(p, p.blockPosition(), skill, 99);
            long till = s.town().settlement.market.treasury();
            s.town().settlement.market.addTreasury(100 - till);
            long purse = com.cybersicilian.exile_core.purse.Purse.balance(p);
            if (wrong == null && !CrimePerks.protect(p, s.victim())) wrong = "at Intimidation 99 a keeper pays to be left alone";
            long paid = wrong == null ? CrimePerks.collect(p, s.town(), s.victim()) : 0;
            if (wrong == null && (paid != com.cybersicilian.exile.rules.crime.CrimeUnlocks.PROTECTION_COPPER
                    || com.cybersicilian.exile_core.purse.Purse.balance(p) != purse + paid
                    || s.town().settlement.market.treasury() != 100 - paid)) {
                wrong = "the week's coin comes out of the town's till into the purse: paid " + paid;
            }
            if (wrong == null && CrimePerks.collect(p, s.town(), s.victim()) != 0) wrong = "paid once a week";
            if (wrong == null && CrimePerks.canShake(p, s.victim())) wrong = "the shop you protect is left alone";
        } finally {
            first.discard();
            second.discard();
            other.discard();
            com.cybersicilian.exile_core.api.MockPlayers.leave(p);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    /** Wrong Guy (Lying 70): a witness who saw the liar from far off names a stranger; one who stood near does not. */
    @GameTest(template = "empty")
    public static void aWitnessFarOffNamesAStranger(GameTestHelper h) {
        net.minecraft.server.level.ServerPlayer p = com.cybersicilian.exile_core.api.MockPlayers.join(h, "wrong_guy");
        var far = h.spawn(net.minecraft.world.entity.EntityType.COW, AT.east(2));
        String wrong = null;
        try {
            far.setNoAi(true);
            far.setPos(p.getX() + com.cybersicilian.exile.rules.crime.CrimeUnlocks.WRONG_GUY_FAR + 4, p.getY(), p.getZ());
            if (LawPerks.wrongGuy(far, p)) wrong = "below Lying 70 a far witness still knows you";
            com.cybersicilian.exile_core.api.MockPlayers.trained(p, p.blockPosition(),
                    com.cybersicilian.exile.rules.Skill.named("lying"), 70);
            if (wrong == null && !LawPerks.wrongGuy(far, p)) wrong = "at Lying 70 a witness far off names a stranger";
            if (wrong == null && LawPerks.wrongGuy(null, p)) wrong = "a witness who is not there names nobody";
        } finally {
            far.discard();
            com.cybersicilian.exile_core.api.MockPlayers.leave(p);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
