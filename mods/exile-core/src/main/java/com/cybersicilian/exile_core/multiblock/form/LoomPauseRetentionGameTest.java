package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.workshop.PowerLoom;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hold and block-entity reload retain both sides of the existing loom stock. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LoomPauseRetentionGameTest {
    private LoomPauseRetentionGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_loom_pause")
    public static void holdRetainsWarpAndClothAcrossReload(GameTestHelper h) {
        var f = FormGameTest.build(h, PowerLoom.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_machine_frame")).orElseThrow();
        for (int x : new int[]{-1, 0, 1}) h.setBlock(c.offset(x, -1, 0), frame);
        for (int x : new int[]{-1, 1}) h.setBlock(c.offset(x, -1, -1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "loom formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.below()), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel fit");
        var yarn = new ItemStack(Items.STRING, 12);
        h.assertTrue(PowerLoom.load(m, PowerLoom.stock(m), yarn) == 12, "warp load");
        h.assertTrue(PowerLoom.pass(m, 64, 1) == 2, "initial paid stroke");
        MachineSettings.set(m, MachineSettings.RUN, 1);
        var held = PowerLoom.INSTANCE.production(m).pass(0, ItemStack.EMPTY, 1, 0, true);
        h.assertTrue(held.status() == Status.PAUSED && PowerLoom.stock(m).count() == 4
                && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 2, "hold changed stock");
        PowerLoom.INSTANCE.serverTick(m);
        var saved = m.saveWithId(h.getLevel().registryAccess());
        m.loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(!MachineSettings.running(m) && PowerLoom.stock(m).count() == 4
                && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 2, "reload lost held stock");
        MachineSettings.set(m, MachineSettings.RUN, 0);
        h.assertTrue(PowerLoom.pass(m, 64, 1) == 1 && PowerLoom.stock(m).count() == 0
                && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 3, "resume lost or duplicated stock");
        h.succeed();
    }
}
