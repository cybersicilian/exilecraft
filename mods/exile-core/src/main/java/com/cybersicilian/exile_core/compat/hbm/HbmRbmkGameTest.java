package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The RBMK formed through Exile Core (#2778, the pack's half of #2525's done-when): {@code hbm:rbmk_3} is built from its
 * definition and struck with a forming hammer as a player would. It forms over its nine columns, and a frame short one
 * shield block does not; a brass speed upgrade against the shield drives the formed reactor's rods faster; every rod
 * out of a fuelled core melts it down, writes land contamination through {@code ContaminationSink} and unforms it.
 * Breeding (#2821): the panel shows each breeder kind's share bred beside the rod it becomes, and a carried spent rod
 * doses hotter than a fresh one.
 * Without the port (mod {@code hbm}) these pass as skipped and their body ({@link HbmRbmkChecks}, which names the
 * port's classes) is never loaded: the guard comes before any reference to it. Each runs in a batch of its own, as the
 * 5×5 frame overruns the empty template.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HbmRbmkGameTest {
    private HbmRbmkGameTest() {}

    @GameTest(template = "empty", batch = "hbm_rbmk_form")
    public static void aStruckRbmkFormsOverItsColumns(GameTestHelper h) {
        if (hbm()) HbmRbmkChecks.forms(h);
        else h.succeed();
    }

    @GameTest(template = "empty", batch = "hbm_rbmk_gap")
    public static void anRbmkShortOneShieldDoesNotForm(GameTestHelper h) {
        if (hbm()) HbmRbmkChecks.gapDoesNotForm(h);
        else h.succeed();
    }

    @GameTest(template = "empty", batch = "hbm_rbmk_speed")
    public static void aSpeedUpgradeOnTheShieldDrivesTheRodsFaster(GameTestHelper h) {
        if (hbm()) HbmRbmkChecks.speedUpgrade(h);
        else h.succeed();
    }

    @GameTest(template = "empty", batch = "hbm_rbmk_meltdown", timeoutTicks = 200)
    public static void everyRodOutMeltsTheFormedCoreIntoTheLand(GameTestHelper h) {
        if (hbm()) HbmRbmkChecks.meltdown(h);
        else h.succeed();
    }

    @GameTest(template = "empty", batch = "hbm_rbmk_breeding")
    public static void thePanelShowsEachBreederKindsShareBred(GameTestHelper h) {
        if (hbm()) HbmRbmkChecks.breedingPanel(h);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSpentRodInAPocketDosesHotterThanAFreshOne(GameTestHelper h) {
        if (hbm()) HbmRbmkChecks.spentRodDosesHotter(h);
        else h.succeed();
    }

    private static boolean hbm() { return ModList.get().isLoaded("hbm"); }
}
