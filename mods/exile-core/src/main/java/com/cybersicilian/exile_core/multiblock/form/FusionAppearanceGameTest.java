package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.power.fusion.FusionReactor;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks the loaded reactor look against plasma state, including blocked and full reports. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FusionAppearanceGameTest {
    private FusionAppearanceGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fusion_appearance")
    public static void plasmaAppearanceSurvivesBlockedReadout(GameTestHelper h) {
        var look = FormTable.INSTANCE.look(FusionReactor.ID);
        var plasma = look.dress().stream().filter(d -> d.model().equals("exile_core:formed/fusion_reactor_plasma")).findFirst().orElseThrow();
        var active = look.dress().stream().filter(d -> d.model().equals("exile_core:formed/fusion_reactor_active")).findFirst().orElseThrow();
        var data = new CompoundTag();
        for (var state : new MachinePanel.Kind[]{MachinePanel.Kind.IDLE, MachinePanel.Kind.BLOCKED, MachinePanel.Kind.WORKING}) {
            h.assertFalse(plasma.shows(state, data, 0), "unlit plasma visible");
            h.assertFalse(active.shows(state, data, 0), "unlit active trim visible");
            data.putBoolean("lit", true);
            h.assertTrue(plasma.shows(state, data, 0), "lit plasma hidden");
            h.assertTrue(active.shows(state, data, 0), "lit active trim hidden");
            data.remove("lit");
        }
        h.succeed();
    }
}
