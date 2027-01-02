package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock27GameTest {
    private FitStock27GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_stock_27", timeoutTicks = 1200)
    public static void removedFeedCannotPayNextStroke(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:escapement_mill_works");
        var job = (HandProcess) FormBehaviours.of(id).orElseThrow();
        var player = MockPlayers.join(h, "fitstock27_mill");
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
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
        var inlet = ports.face(ports.inlet());
        var outlet = ports.face(ports.outlet());
        h.assertTrue(inlet.insertItem(0, new ItemStack(job.input(), 32), false).isEmpty(), "feed rejected");
        job.work(master, level);
        long deadline = master.data().getLong("stroke_ready");
        h.assertTrue(deadline > level.getGameTime() && inlet.getStackInSlot(0).getCount() == 16
                && outlet.getStackInSlot(0).getCount() == 8, "first paid stroke wrong");
        int before = player.getInventory().countItem(job.input());
        h.assertTrue(ports.act(player, MachinePanels.TAKE, MachinePanels.IN, 0), "feed reclaim failed");
        h.assertTrue(inlet.getStackInSlot(0).isEmpty()
                && player.getInventory().countItem(job.input()) == before + 16, "reclaimed feed wrong");
        var stock = master.data().getCompound("stroke_stock").copy();
        int rotation = master.data().getInt("shaft_rpm_ticks");
        job.work(master, level);
        h.assertTrue(master.data().getLong("stroke_ready") == deadline
                && master.data().getCompound("stroke_stock").equals(stock), "changed during recovery");
        MachineSettings.set(master, MachineSettings.RUN, 1);
        long delay = deadline - level.getGameTime() + 1;
        h.assertTrue(delay < 1100, "recovery exceeds test window");
        h.runAfterDelay(delay, () -> {
            try {
                h.assertTrue(level.getBlockEntity(at) == master, "mill unloaded");
                MachineSettings.set(master, MachineSettings.RUN, 0);
                job.work(master, level);
                h.assertTrue(inlet.getStackInSlot(0).isEmpty()
                        && outlet.getStackInSlot(0).getCount() == 8
                        && player.getInventory().countItem(job.input()) == before + 16
                        && master.data().getCompound("stroke_stock").equals(stock)
                        && master.data().getLong("stroke_ready") == deadline
                        && master.data().getInt("shaft_rpm_ticks") == rotation,
                        "empty feed changed stock, output, recovery or rotation");
                h.succeed();
            } finally {
                FormGameTest.clear(h, frame);
                MockPlayers.leave(player);
            }
        });
    }
}
