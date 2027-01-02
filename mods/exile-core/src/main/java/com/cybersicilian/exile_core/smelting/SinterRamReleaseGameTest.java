package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A stale ram load must be cleared without removing another shaft consumer. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SinterRamReleaseGameTest {
    private SinterRamReleaseGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="sinter_ram_release")
    public static void conventionalTickAndUnloadReleaseOnlyRam(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(SinteringFurnace.ID), "furnace fixture unavailable");
        var level = h.getLevel();
        var frame = FormGameTest.build(h, SinteringFurnace.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "formation failed");
            var master = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            h.assertTrue(master != null && !PanelControl.modular(master), "conventional master required");
            var part = Bays.at(master, 0, 2, -2);
            var shaft = part.above();
            var neighbor = shaft.relative(Direction.EAST);
            FormedStress.set(level, shaft, part, 8);
            FormedStress.set(level, shaft, neighbor, 3);
            try {
                h.assertTrue(FormedStress.at(level, shaft, part) == 8, "Create stress unavailable");
                SinterTools.tick(master, level);
                h.assertTrue(FormedStress.at(level, shaft, part) == 0, "inactive tick retained ram load");
                h.assertTrue(FormedStress.at(level, shaft, neighbor) == 3, "tick erased another consumer");
                FormedStress.set(level, shaft, part, 8);
                SinteringFurnace.INSTANCE.unloaded(master);
                h.assertTrue(FormedStress.at(level, shaft, part) == 0, "unload retained ram load");
                h.assertTrue(FormedStress.at(level, shaft, neighbor) == 3, "unload erased another consumer");
                h.succeed();
            } finally {
                FormedStress.set(level, shaft, part, 0);
                FormedStress.set(level, shaft, neighbor, 0);
            }
        } finally {
            FormGameTest.clear(h, frame);
        }
    }
}
