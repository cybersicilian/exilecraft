package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile.rules.boss.ConcordRules;
import com.cybersicilian.exile.rules.boss.ConcordRules.Coupling;
import com.cybersicilian.exile.rules.boss.ConcordRules.Engine;
import com.cybersicilian.exile.rules.boss.ConcordRules.Lever;
import com.cybersicilian.exile.rules.boss.ConcordRules.State;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.concord.ConcordYard.Third;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Concord Engine, headless (docs/bosses/25-concord-engine.md § GameTests, #2074): each coupling springs only by
 * its own lever; locked reins check the lunge at 80% so the bedplate cannot spring; with the perch out the worm takes
 * the warmest thing; a cold coupling does not spring; the Split's shares are equal; an engine kept out never joins
 * the recoupled body and the missing thirds count; all three kept out couples nothing; the yard's thirds; the dais's
 * sockets; and, with the four entities in the world, the call yokes the three engines under the one bar and the
 * director holds one wind-up at a time.
 *
 * <p>Left for a live fight: the march into the cradle, the crane thrown by the bedplate, a sortie and the rim's stoop,
 * the last engine alone, the empty-yard reset, Fed to the Worm freed by a sprung coupling, Hollow's guarded road.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ConcordGameTest {
    private ConcordGameTest() {
    }

    private static ConcordRules.Couplings whole() {
        return new ConcordRules.Couplings(EnumSet.allOf(Engine.class), false);
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "concord_rules")
    public static void eachCouplingSpringsByItsOwnLever(GameTestHelper helper) {
        ConcordRules.Couplings c = whole();
        helper.assertFalse(c.pull(Lever.OVERREACH) || c.boltsBare(), "an overreach bared the bolts while the reins held");
        helper.assertTrue(Math.abs(c.lungeReach(10.0) - 8.0) < 1.0E-9, "locked reins did not check the lunge at 80%");
        helper.assertTrue(c.lungeQuarry() == ConcordRules.Quarry.MARK, "a locked perch did not see for the worm");
        helper.assertTrue(c.pull(Lever.STALL) && c.state(Coupling.PERCH) == State.SPRUNG, "a stall did not spring the perch");
        helper.assertTrue(c.state(Coupling.REINS) == State.LOCKED && c.state(Coupling.BEDPLATE) == State.LOCKED,
                "a stall sprang more than the perch");
        helper.assertTrue(c.lungeQuarry() == ConcordRules.Quarry.WARMEST, "with the perch out the worm still took the mark");
        helper.assertFalse(c.attacks(Engine.HARRIER), "a sprung perch did not ground the Harrier");
        helper.assertTrue(c.pull(Lever.KNOT) && c.state(Coupling.REINS) == State.SPRUNG, "a knot did not spring the reins");
        helper.assertFalse(c.pull(Lever.OVERREACH), "an overreach sprang the bedplate outright");
        helper.assertTrue(c.boltsBare(), "an overreach with the reins out did not bare the bolts");
        helper.assertFalse(c.hitBolts(ConcordRules.BOLT_SHARE / 2.0), "half the bolts' share sheared them");
        helper.assertTrue(c.hitBolts(ConcordRules.BOLT_SHARE / 2.0) && c.state(Coupling.BEDPLATE) == State.SPRUNG,
                "the bolts' whole share did not spring the bedplate");
        helper.assertTrue(c.hanging() && c.weak(Engine.LEVIATHAN) == ConcordRules.HANGING, "all three sprung did not hang it open");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "concord_rules")
    public static void aColdCouplingDoesNotSpring(GameTestHelper helper) {
        ConcordRules.Couplings c = whole();
        for (int i = 0; i < ConcordRules.COLD_AFTER; i++) {
            helper.assertTrue(c.pull(Lever.STALL), "spring " + (i + 1) + " of the perch was refused");
            for (int t = 0; t < ConcordRules.SPRUNG_TICKS + ConcordRules.RELOCK_TICKS; t++) c.tick();
        }
        helper.assertTrue(c.state(Coupling.PERCH) == State.COLD, "a third relock did not go cold: " + c.state(Coupling.PERCH));
        helper.assertFalse(c.pull(Lever.STALL), "a cold perch sprang");
        helper.assertTrue(c.holds(Coupling.PERCH) && !c.lit(Coupling.PERCH), "a cold perch does not hold dark");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "concord_rules")
    public static void sharesAndTheRecouple(GameTestHelper helper) {
        helper.assertTrue(Math.abs(ConcordRules.share(0.6, 3) - 0.2) < 1.0E-9, "the Split's shares are not equal thirds");
        Set<Engine> in = ConcordRules.reaches(EnumSet.noneOf(Engine.class), true, false, false);
        helper.assertFalse(in.contains(Engine.HARRIER), "a floored Harrier reached the cradle");
        helper.assertTrue(ConcordRules.couples(in), "the worm and the crane did not couple without the Harrier");
        ConcordRules.Couplings two = new ConcordRules.Couplings(in, false);
        helper.assertFalse(two.has(Coupling.PERCH), "a body without the Harrier has a perch");
        helper.assertTrue(two.lungeQuarry() == ConcordRules.Quarry.WARMEST, "a body without the Harrier still marks");
        helper.assertTrue(ConcordRules.missingBonus(3 - in.size()) == 1.0 + ConcordRules.MISSING_BONUS, "one missing third is not counted");
        Set<Engine> none = ConcordRules.reaches(EnumSet.noneOf(Engine.class), true, true, true);
        helper.assertTrue(none.isEmpty() && !ConcordRules.couples(none), "all three kept out still coupled");
        helper.assertFalse(ConcordRules.couples(EnumSet.of(Engine.LEVIATHAN, Engine.HARRIER)),
                "the worm and the Harrier coupled with no crane between them");
        helper.assertTrue(ConcordRules.recouples(0.3, false, 0) && !ConcordRules.recouples(0.3, false, 1), "the recouple comes once");
        helper.assertTrue(ConcordRules.recouples(0.45, true, 0) && ConcordRules.recouples(0.2, true, 1)
                && !ConcordRules.recouples(0.3, true, 1), "Dissonant's recouple does not come twice, at 45% and 20%");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "concord_yard")
    public static void theYardsThirdsAndTheDais(GameTestHelper helper) {
        ConcordYard yard = ConcordYard.ofDais(new BlockPos(0, 64, 0), Direction.EAST);
        helper.assertTrue(Math.abs(yard.middle().x - (ConcordYard.DAIS + 0.5)) < 1.0E-6, "the cradle is not ahead of the dais: " + yard.middle());
        for (Third third : Third.values()) {
            helper.assertTrue(yard.third(yard.ground(third)) == third, third + "'s ground is not in its own third");
            helper.assertTrue(yard.holds(yard.bay(third)), third + "'s bay is outside the yard");
        }
        helper.assertTrue(yard.third(yard.middle().add(10.0, 0.0, 0.0)) == Third.SPOIL, "straight ahead of the dais is not spoil");
        helper.assertTrue(yard.third(yard.middle().add(-5.0, 0.0, 9.0)) == Third.WORK, "the dais's right hand is not the work third");
        helper.assertTrue(yard.overRim(yard.middle().add(0.0, ConcordYard.RIM + 1.0, 0.0)) && !yard.overRim(yard.middle().add(0.0, 5.0, 0.0)),
                "the stall line is not the rim");
        helper.assertFalse(yard.holds(yard.middle().add(ConcordYard.HALF + 6.0, 0.0, 0.0)), "outside the wall is in the fight");
        helper.assertTrue(MusterDaisBlock.socket(new ItemStack(MusterDaisBlock.couplings().get(1))) == 1
                && MusterDaisBlock.socket(ItemStack.EMPTY) == -1, "the dais's sockets do not know their couplings");
        helper.assertTrue(ConcordRig.PARTS.zones().size() <= BossParts.MAX_ZONES, "the couplings do not fit the zones");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "concord_muster")
    public static void theCallYokesThreeEnginesUnderOneBar(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-2, 0, -2), new BlockPos(4, 0, 4), () -> {
            Vec3 middle = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
            ConcordEngineEntity concord = ConcordEngineEntity.callAt(helper.getLevel(), null, new ConcordYard(middle, Direction.EAST));
            helper.assertTrue(concord != null, "the Concord could not be called");
            MusterDirector director = concord.musterDirector();
            for (Engine kind : Engine.values()) {
                FrontierBoss engine = director.engine(kind);
                Muster m = director.muster(kind);
                helper.assertTrue(engine != null && m != null && m.coupled() && m.concord() == concord, kind + " was not yoked");
                helper.assertFalse(m.mayAct(), kind + " may strike through the call");
                helper.assertTrue(m.sprungTicks(7) == ConcordRules.SPRUNG_TICKS, kind + "'s lever does not hold as long as a coupling");
                helper.assertTrue(m.holdsDeath() && engine.isAlive(), kind + " died of its own while yoked");
            }
            helper.assertTrue(concord.stage() == ConcordEngineEntity.Stage.CALL, "the call did not open the fight");
            FrontierBoss worm = director.engine(Engine.LEVIATHAN), crane = director.engine(Engine.FOREMAN);
            // Each engine holds its wake clip as a wind-up of its own (musterWake), and an engine mid-move is never
            // held by the director: the rule is read once the wakes are over, with only the crane winding.
            for (Engine kind : Engine.values()) director.engine(kind).dropBlows();
            helper.assertFalse(worm.windingUp() || crane.windingUp(), "an engine still winds with its blows dropped");
            crane.reel(20);
            director.tick();
            helper.assertFalse(director.quiet(), "a winding engine left the director quiet");
            helper.assertFalse(director.mayStart(worm, ConcordRules.TELL_GAP), "a second wind-up was let through over the first");
            helper.assertTrue(director.mayStart(crane, ConcordRules.TELL_GAP), "an engine was held by its own wind-up");
            concord.discard();
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(worm.isRemoved() && crane.isRemoved(), "the engines outlived a discarded Concord");
                helper.succeed();
            });
        });
    }
}
