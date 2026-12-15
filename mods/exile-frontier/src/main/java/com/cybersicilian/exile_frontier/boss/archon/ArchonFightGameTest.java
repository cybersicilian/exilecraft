package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rest of the Archon's second slice (docs/bosses/22-archon.md; #3112): the Seal Arc's shape and its doorway
 * round a pattern, the Spent Iterations' cap, a pattern's per-limb record, his two sizes, and the step back into
 * phase 2. The first three read plain numbers and spawn nothing; the last two put him on the test's floor, outside
 * the Cold Room, where the spot he wakes on stands for the plinth.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArchonFightGameTest {
    private ArchonFightGameTest() {
    }

    private static final Vec3 C = new Vec3(0.0, 0.0, 0.0);

    @GameTest(template = "empty")
    public static void theSealStandsOnItsArcAndNowhereElse(GameTestHelper helper) {
        Vec3 middle = ArchonSeals.point(C, 0.0F, 0.0);
        helper.assertTrue(Math.abs(middle.x) < 1.0E-6 && Math.abs(middle.z - ArchonSeals.RADIUS) < 1.0E-6,
                "facing south (yaw 0) the arc's middle is 9 blocks south of him");
        helper.assertTrue(ArchonSeals.inSpan(C, 0.0F, ArchonSeals.point(C, 0.0F, 59.0)), "59° off the middle is on the arc");
        helper.assertTrue(!ArchonSeals.inSpan(C, 0.0F, ArchonSeals.point(C, 0.0F, 61.0)), "61° off is past its end");
        helper.assertTrue(!ArchonSeals.inSpan(C, 0.0F, new Vec3(0.0, 0.0, -9.0)), "behind him there is no wall: it never closes");
        helper.assertTrue(ArchonSeals.stands(C, 0.0F, new Vec3(0.0, 1.0, 9.0), List.of()), "the wall stands at its middle");
        helper.assertTrue(!ArchonSeals.stands(C, 0.0F, new Vec3(0.0, 4.5, 9.0), List.of()), "and is 4 blocks high, no more");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aPatternKeepsADoorwayInTheSeal(GameTestHelper helper) {
        Vec3 at = new Vec3(0.0, 0.0, 9.0);
        helper.assertTrue(!ArchonSeals.stands(C, 0.0F, at, List.of(new Vec3(1.0, 0.0, 9.0))),
                "a pattern a block along the arc leaves the wall open there");
        helper.assertTrue(!ArchonSeals.stands(C, 0.0F, at, List.of(new Vec3(0.0, 0.0, 7.6))),
                "and so does one 1.4 blocks inside it");
        helper.assertTrue(ArchonSeals.stands(C, 0.0F, at, List.of(new Vec3(3.0, 0.0, 9.0))),
                "a pattern 3 blocks along does not");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSealSetsYouBackOnTheSideYouCameFrom(GameTestHelper helper) {
        Vec3 inside = new Vec3(0.0, 0.0, 8.8), outside = new Vec3(0.0, 0.0, 9.3);
        helper.assertTrue(ArchonSeals.sideOf(C, inside) == -1 && ArchonSeals.sideOf(C, outside) == 1, "the two sides of the arc");
        double clear = ArchonSeals.THICK + ArchonSeals.PUSH;
        helper.assertTrue(Math.abs(ArchonSeals.setBack(C, inside, -1).z - (ArchonSeals.RADIUS - clear)) < 1.0E-6,
                "from inside you are set a block clear of the wall, inside");
        helper.assertTrue(Math.abs(ArchonSeals.setBack(C, inside, 1).z - (ArchonSeals.RADIUS + clear)) < 1.0E-6,
                "having come through from outside you are set back outside");
        helper.assertTrue(ArchonSeals.setBack(C, new Vec3(0.0, 2.5, 8.8), -1).y == 2.5, "at the height you were");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSpentIterationsKeepToTheirCap(GameTestHelper helper) {
        helper.assertTrue(ArchonAttacks.spentCap(1, 2) == 1 && ArchonAttacks.spentCap(1, 3) == 1, "one, solo, in both phases");
        helper.assertTrue(ArchonAttacks.spentCap(4, 2) == 2 && ArchonAttacks.spentCap(4, 3) == 3, "two for four, three in phase 3");
        helper.assertTrue(ArchonAttacks.spentCap(8, 2) == 4 && ArchonAttacks.spentCap(8, 3) == 5, "four for eight, five in phase 3");
        helper.assertTrue(SpentIterationEntity.HIT_CAP * 2.0F == SpentIterationEntity.HEALTH, "no hit takes more than half of one");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aPatternHoldsEachLimbsHurt(GameTestHelper helper) {
        helper.assertTrue(ArchonPattern.pack(null, 1.0F) == 0, "whole hearts: every limb whole");
        helper.assertTrue(ArchonPattern.pack(null, 0.5F) == 0x888888, "half the hearts: every limb half dark");
        BodyHealth body = new BodyHealth();
        for (BodyPart part : BodyPart.values()) body.set(part, 10.0, 10);
        body.set(BodyPart.HEAD, 5.0, 10);
        body.set(BodyPart.LEFT_LEG, 0.0, 10);
        int packed = ArchonPattern.pack(body, 1.0F);
        helper.assertTrue(packed == (8 | 15 << BodyPart.LEFT_LEG.ordinal() * 4),
                "a half-hurt head and a broken left leg are held as such, the rest whole: " + Integer.toHexString(packed));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void heIsTheShellsSizeUntilHeLeavesIt(GameTestHelper helper) {
        ArchonEntity archon = helper.spawn(FrontierRegistries.ARCHON.get(), new BlockPos(1, 2, 1));
        helper.assertTrue(Math.abs(archon.getBbWidth() - ArchonEntity.SHELL_W) < 0.01F
                && Math.abs(archon.getBbHeight() - ArchonEntity.SHELL_H) < 0.01F,
                "in the shell he is 1.75 by 4.0, was " + archon.getBbWidth() + " by " + archon.getBbHeight());
        archon.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void intoPhaseTwoHeStepsBackAndOpensTheWings(GameTestHelper helper) {
        ArchonEntity archon = helper.spawn(FrontierRegistries.ARCHON.get(), new BlockPos(1, 2, 1));
        helper.assertTrue(!archon.wingsOpen() && !archon.steppingBack(), "he starts with the wings shut");
        helper.runAfterDelay(5, () -> archon.setHealth(archon.getMaxHealth() * 0.6F));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(archon.phase() == 2, "under 65% he is in phase 2, was " + archon.phase());
            helper.assertTrue(archon.steppingBack() && archon.wingsOpen(), "he is stepping back with the wings open");
            helper.assertTrue(archon.named(0) && !archon.named(com.cybersicilian.exile_frontier.foundry.ColdRoom.DOOR),
                    "outside the Cold Room every place but the door stands for a named pod");
            float before = archon.getHealth();
            archon.hurt(helper.getLevel().damageSources().generic(), 50.0F);
            helper.assertTrue(archon.getHealth() == before, "nothing lands on him while he steps back");
        });
        helper.runAfterDelay(10 + ArchonEntity.STEP_BACK + 5, () -> {
            helper.assertTrue(!archon.steppingBack(), "60 ticks on he has stepped back");
            helper.assertTrue(archon.wingsOpen(), "and the wings stay open");
            archon.discard();
            helper.succeed();
        });
    }
}
