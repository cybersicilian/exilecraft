package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.vohr.VohrCombos.Move;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.Act;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Vohr Ym Terat's strings on her (#2073, docs/bosses/24-vohr-ym-terat.md § Combos): her own fight opens and dances
 * them, with her reads, her director and her blows; the test only narrows the moves she may pick
 * ({@link VohrCombos#rehearseForTest}) so one branch runs at a time. A player who goes behind her after a sweep gets
 * the Turning; a lone player is struck once in a string, never twice. Each test is its own batch, so no other test's
 * player stands near enough to be her next partner.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VohrGameTest {
    private VohrGameTest() {
    }

    /** Blocks between her and her partner: inside the sweep (2 to 5.5) and the Turning (1.5 to 5). */
    private static final double FRONT = 3.5, BEHIND = 3.0;
    /** Ticks after a string ends in which a blow it threw may still be counted. */
    private static final int SETTLE = 5;

    /** Her first string as the test sees it: the links in order, and her blows on the player while it ran. */
    private static final class Watch {
        final List<Move> moves = new ArrayList<>();
        int hits = -1, after = -1;
        private int base;

        void tick(VohrYmTeratEntity her, TestPlayer player) {
            VohrCombos combos = her.attacks().combos();
            @Nullable Move move = combos.move();
            if (after < 0 && move != null) {
                if (moves.isEmpty()) base = blows(her, player);
                if (moves.isEmpty() || moves.get(moves.size() - 1) != move) moves.add(move);
            } else if (after < 0 && !moves.isEmpty()) {
                after = 0;
            } else if (after >= 0 && after < SETTLE && ++after == SETTLE) {
                hits = blows(her, player) - base;
            }
        }

        boolean done() {
            return hits >= 0;
        }

        private static int blows(VohrYmTeratEntity her, TestPlayer player) {
            return (int) player.hits.stream().filter(s -> s.getEntity() == her).count();
        }
    }

    private static VohrYmTeratEntity her(GameTestHelper helper, TestPlayer partner, Move... moves) {
        VohrYmTeratEntity her = helper.spawn(FrontierRegistries.VOHR_YM_TERAT.get(), new BlockPos(1, 2, 1));
        TestEnd.then(helper, her::discard);
        her.attacks().combos().rehearseForTest(EnumSet.copyOf(List.of(moves)));
        her.face(partner.position()); // her partner before her, however she was spawned
        her.setTarget(partner);
        return her;
    }

    private static TestPlayer partner(GameTestHelper helper, String name) {
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))).add(0.0, 0.0, FRONT);
        return TestPlayers.spawn(helper, at, name);
    }

    /**
     * She opens with the sweep on a player before her; the player slips behind her before it lands, so on the beat she
     * reads them there and answers with the Turning, which takes them. A lone partner struck, the string ends there.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "vohr_turning")
    public static void vohrStringBranchesOnTheDodge(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-7, 0, -7), new BlockPos(9, 0, 9), () -> {
            TestPlayer player = partner(helper, "vohr_dodger");
            VohrYmTeratEntity her = her(helper, player, Move.SWEEP, Move.TURNING);
            Watch watch = new Watch();
            boolean[] slipped = {false};
            helper.onEachTick(() -> {
                watch.tick(her, player);
                if (!slipped[0] && watch.moves.equals(List.of(Move.SWEEP))) {
                    slipped[0] = true;
                    Vec3 ahead = Vec3.directionFromRotation(0.0F, her.getYRot());
                    Vec3 to = her.position().subtract(ahead.x * BEHIND, 0.0, ahead.z * BEHIND);
                    player.moveTo(to.x, her.getY(), to.z, 0.0F, 0.0F);
                }
            });
            helper.succeedWhen(() -> {
                helper.assertTrue(watch.done(), "her first string has not ended: " + watch.moves);
                helper.assertTrue(watch.moves.equals(List.of(Move.SWEEP, Move.TURNING)),
                        "went behind her after the sweep, she danced " + watch.moves);
                helper.assertTrue(watch.hits == 1, "a lone player was struck " + watch.hits + " times in one string");
            });
        });
    }

    /**
     * A lone player stands in the sweep and takes it. The backhand would answer a player still before her, but the
     * string has drawn their blood and there is no one else, so it ends after one link and one blow.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "vohr_lone")
    public static void vohrNeverStrikesALonePartnerTwice(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-7, 0, -7), new BlockPos(9, 0, 9), () -> {
            TestPlayer player = partner(helper, "vohr_lone");
            VohrYmTeratEntity her = her(helper, player, Move.SWEEP, Move.SWEEP_BACK);
            Watch watch = new Watch();
            helper.onEachTick(() -> watch.tick(her, player));
            helper.succeedWhen(() -> {
                helper.assertTrue(her.attacks().combos().baked(Act.SWEEP_BACK), "her backhand clip is not baked");
                helper.assertTrue(watch.done(), "her first string has not ended: " + watch.moves);
                helper.assertTrue(watch.moves.equals(List.of(Move.SWEEP)),
                        "her sweep struck a lone player, and she danced on: " + watch.moves);
                helper.assertTrue(watch.hits == 1, "a lone player was struck " + watch.hits + " times in one string");
            });
        });
    }
}
