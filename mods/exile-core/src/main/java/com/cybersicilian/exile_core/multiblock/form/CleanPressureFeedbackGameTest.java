package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Distinguishes failed purge reasons without granting room authority or consuming supply. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CleanPressureFeedbackGameTest {
    private CleanPressureFeedbackGameTest() {}

    @GameTest(template="empty", batch="clean_pressure_feedback")
    public static void distinguishesPurgeFailures(GameTestHelper h) {
        var unready=new FilterStation.Snapshot("filters 0/1", 24, 0, false);
        var ready=new FilterStation.Snapshot("clean", 24, 1, true);
        var large=new FilterStation.Snapshot("clean", 900, 1, true);
        h.assertTrue(StationPanel.cleanPressureProblem(unready,0,800).contains("filters 0/1"), "missing filter reason");
        h.assertTrue(StationPanel.cleanPressureProblem(ready,30,800).contains("30 Pa"), "missing full head reason");
        h.assertTrue(StationPanel.cleanPressureProblem(large,0,800).contains("increase compression"), "missing fan reason");
        h.assertTrue(StationPanel.cleanPressureProblem(ready,0,800)==null, "valid purge rejected");
        h.succeed();
    }
}
