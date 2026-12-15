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
}
