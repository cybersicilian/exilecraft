package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A paid mill stroke retains its recovery deadline and inventory in a saved entity. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class EscapementRecoveryGameTest {
    private EscapementRecoveryGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "escapement_recovery", timeoutTicks = 200)
    public static void paidStrokeSurvivesSerialization(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:escapement_mill_works");
        var job = (HandProcess) FormBehaviours.of(id).orElseThrow();
        var player = MockPlayers.join(h, "mill_recovery");
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
        try {
            var level = h.getLevel();
            var at = h.absolutePos(frame.controller());
            var outcome = frame.hammer().isEmpty() ? FormService.strike(level, at, player, spec -> true)
                    : FormService.strike(level, at, player, frame.hammer());
            h.assertTrue(outcome == FormService.Outcome.FORMED, "mill did not form");
            var master = (FormedMasterBlockEntity) level.getBlockEntity(at);
            h.assertTrue(master != null && id.equals(master.definition()), "wrong controller");
            MachineSettings.set(master, MachineSettings.RUN, 0);
            MachineSettings.set(master, MachineSettings.EJECT, 1);
            var ports = job.ports(master);
            var inlet = ports.face(ports.inlet());
            var outlet = ports.face(ports.outlet());
            h.assertTrue(inlet.insertItem(0, new ItemStack(job.input(), 32), false).isEmpty(), "mill feed rejected");
            job.work(master, level);
            long deadline = master.data().getLong("stroke_ready");
            h.assertTrue(deadline > level.getGameTime() && inlet.getStackInSlot(0).getCount() == 16
                    && outlet.getStackInSlot(0).getCount() == 8, "first paid stroke wrong");
            var saved = master.saveWithoutMetadata(level.registryAccess());
            var restored = new FormedMasterBlockEntity(at, master.getBlockState());
            restored.loadWithComponents(saved, level.registryAccess());
            h.assertTrue(restored.data().getLong("stroke_ready") == deadline
                    && restored.data().getInt("stroke_period") == master.data().getInt("stroke_period")
                    && restored.data().getCompound("stroke_stock").equals(master.data().getCompound("stroke_stock")),
                    "paid stroke state changed in serialization");
            job.work(master, level);
            h.assertTrue(inlet.getStackInSlot(0).getCount() == 16 && outlet.getStackInSlot(0).getCount() == 8
                    && master.data().getLong("stroke_ready") == deadline, "recovery paid twice");
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
            MockPlayers.leave(player);
        }
    }
}
