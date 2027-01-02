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

/** Checks a second mill stroke after its actual recovery deadline. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario27GameTest {
    private Scenario27GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "scenario27", timeoutTicks = 1200)
    public static void secondStrokeAfterRecovery(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:escapement_mill_works");
        var job = (HandProcess) FormBehaviours.of(id).orElseThrow();
        var player = MockPlayers.join(h, "scenario27_mill");
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
        try {
        var level = h.getLevel();
        var at = h.absolutePos(frame.controller());
        var outcome = frame.hammer().isEmpty() ? FormService.strike(level, at, player, spec -> true)
                : FormService.strike(level, at, player, frame.hammer());
        h.assertTrue(outcome == FormService.Outcome.FORMED, "mill did not form");
        var master = (FormedMasterBlockEntity) level.getBlockEntity(at);
        h.assertTrue(master != null && id.equals(master.definition()), "wrong mill controller");
        MachineSettings.set(master, MachineSettings.RUN, 0);
        MachineSettings.set(master, MachineSettings.EJECT, 1);
        var ports = job.ports(master);
        var member = master.worldPos(master.layout().cellsOf(ports.inlet()).getFirst());
        h.assertTrue(level.isLoaded(member) && level.getBlockEntity(member) != null, "inlet member not loaded");
        var inlet = ports.face(ports.inlet());
        var outlet = ports.face(ports.outlet());
        h.assertTrue(inlet.insertItem(0, new ItemStack(job.input(), 32), false).isEmpty(), "feed rejected");
        job.work(master, level);
        long deadline = master.data().getLong("stroke_ready");
        h.assertTrue(deadline > level.getGameTime() && inlet.getStackInSlot(0).getCount() == 16
                && outlet.getStackInSlot(0).getCount() == 8, "first stroke wrong");
        job.work(master, level);
        h.assertTrue(inlet.getStackInSlot(0).getCount() == 16 && outlet.getStackInSlot(0).getCount() == 8,
                "paid again before recovery");
        MachineSettings.set(master, MachineSettings.RUN, 1);
        long delay = deadline - level.getGameTime() + 1;
        h.assertTrue(delay < 1100, "recovery exceeds test window");
        h.runAfterDelay(delay, () -> {
            try {
                h.assertTrue(level.isLoaded(member) && level.getBlockEntity(at) == master, "mill unloaded");
                MachineSettings.set(master, MachineSettings.RUN, 0);
                job.work(master, level);
                h.assertTrue(inlet.getStackInSlot(0).isEmpty() && outlet.getStackInSlot(0).getCount() == 16,
                        "second stroke did not consume and produce one batch");
                h.succeed();
            } finally {
                FormGameTest.clear(h, frame);
                MockPlayers.leave(player);
            }
        });
        } catch (RuntimeException | Error failure) {
            FormGameTest.clear(h, frame);
            MockPlayers.leave(player);
            throw failure;
        }
    }
}
