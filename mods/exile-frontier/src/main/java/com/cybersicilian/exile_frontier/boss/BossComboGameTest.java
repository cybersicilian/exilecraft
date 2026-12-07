package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossCombo.Link;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * {@link BossCombo}'s rules, with a dancer of its own and no boss: a string opens on its read, branches on where the
 * partner went at each beat, keeps a count, stops at its budget, never strikes one partner twice (it turns to the next
 * or ends), skips a move it can't dance, and says whether it ran clean.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossComboGameTest {
    private BossComboGameTest() {
    }

    private enum Step { CUT, HOOK, STEP, SPIN }

    /** Where the test dancer reads its partner: ahead or behind. */
    private enum Side { AHEAD, BEHIND }

    private static final class Dancer implements BossCombo.Dancer<Step, Side> {
        Side side = Side.AHEAD;
        final List<Step> danced = new ArrayList<>();
        final List<LivingEntity> partners = new ArrayList<>();
        final Set<Step> barred = EnumSet.noneOf(Step.class);
        @Nullable LivingEntity spare;
        @Nullable Boolean clean;
        int links, held;

        @Override
        public Side read(LivingEntity partner) {
            return side;
        }

        @Override
        public boolean can(Step move) {
            return !barred.contains(move);
        }

        @Override
        public boolean perform(Step move, LivingEntity partner) {
            danced.add(move);
            partners.add(partner);
            return true;
        }

        @Override
        public int beat(Step move) {
            return 4;
        }

        @Override
        public void between(Step next, LivingEntity partner, int ticks) {
            held += ticks;
        }

        @Override
        public @Nullable LivingEntity nextPartner(Set<UUID> bled) {
            return spare != null && !bled.contains(spare.getUUID()) ? spare : null;
        }

        @Override
        public void ended(boolean clean, int links) {
            this.clean = clean;
            this.links = links;
        }
    }

    private static final List<Link<Step, Side>> LINKS = List.of(
            new Link<>(null, s -> s == Side.AHEAD, Step.CUT, 0, 1),
            new Link<>(Step.CUT, s -> s == Side.BEHIND, Step.HOOK, 2, 1),
            new Link<>(Step.CUT, s -> s == Side.AHEAD, Step.CUT, 3, 1),
            new Link<>(Step.HOOK, s -> true, Step.SPIN, 2, 1),
            new Link<>(Step.HOOK, s -> true, Step.STEP, 2, 1));

    /** Runs the combo until it stops, at most {@code ticks} ticks. */
    private static void run(BossCombo<Step, Side> combo, int ticks) {
        for (int i = 0; i < ticks && combo.running(); i++) combo.tick();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "boss_combo")
    public static void stringsBranchStopAndNeverStrikeTwice(GameTestHelper helper) {
        TestPlayer a = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))), "combo_a");
        TestPlayer b = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 1))), "combo_b");
        helper.runAtTickTime(2, () -> {
            // Branch: the partner went behind after the cut, so the hook; then the spin or the step (the step barred).
            Dancer d = new Dancer();
            d.barred.add(Step.STEP);
            BossCombo<Step, Side> combo = new BossCombo<>(d, LINKS, RandomSource.create(7L));
            helper.assertTrue(combo.open(a, 3), "no opener held for a partner ahead");
            d.side = Side.BEHIND;
            run(combo, 40);
            helper.assertTrue(d.danced.equals(List.of(Step.CUT, Step.HOOK, Step.SPIN)), "danced " + d.danced);
            helper.assertTrue(Boolean.TRUE.equals(d.clean) && d.links == 3, "a clean string of three ended " + d.clean + " " + d.links);
            helper.assertTrue(d.held == 4, "held " + d.held + " ticks between links, not the two gaps of 2");

            // A count of 5: the opener's blow (tick 4) is the downbeat. Cut to cut has a gap of 3, which would land the
            // next blow at tick 11; the next count is tick 14, so the gap stretches to 6.
            Dancer timed = new Dancer();
            BossCombo<Step, Side> waltz = new BossCombo<>(timed, LINKS, RandomSource.create(7L), 5.0);
            waltz.open(a, 2);
            run(waltz, 40);
            helper.assertTrue(timed.held == 6, "danced to a count of 5, the gap was " + timed.held + ", not 6");

            // Budget: cut after cut stops at two.
            Dancer budget = new Dancer();
            BossCombo<Step, Side> twice = new BossCombo<>(budget, LINKS, RandomSource.create(7L));
            twice.open(a, 2);
            run(twice, 40);
            helper.assertTrue(budget.danced.size() == 2, "a budget of two danced " + budget.danced);

            // Blood: the cut struck its partner, so the next link turns to the spare; struck again, the string ends.
            Dancer blood = new Dancer();
            blood.spare = b;
            BossCombo<Step, Side> bled = new BossCombo<>(blood, LINKS, RandomSource.create(7L));
            bled.open(a, 5);
            bled.drewBlood(a);
            run(bled, 40);
            helper.assertTrue(blood.partners.size() >= 2 && blood.partners.get(1) == b, "the second link didn't turn to the spare");
            helper.assertTrue(Boolean.FALSE.equals(blood.clean), "a string that drew blood ended clean");

            Dancer lone = new Dancer();
            BossCombo<Step, Side> once = new BossCombo<>(lone, LINKS, RandomSource.create(7L));
            once.open(a, 5);
            once.drewBlood(a);
            run(once, 40);
            helper.assertTrue(lone.danced.size() == 1 && Boolean.FALSE.equals(lone.clean), "a lone partner was struck twice: " + lone.danced);

            TestPlayers.remove(a);
            TestPlayers.remove(b);
            helper.succeed();
        });
    }
}
