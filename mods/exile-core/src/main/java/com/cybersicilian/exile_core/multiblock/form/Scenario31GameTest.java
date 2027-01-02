package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Proposed source fixture: payment, stage holds, obstructed clearance, and discharge. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario31GameTest {
    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="scenario31_lehr")
    public static void paidCycleHoldsAtEachStage(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:glazing_lehr");
        var f = FormGameTest.build(h, id, FormGameTest.hammer());
        try {
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:brass_machine_frame"));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 0; z++)
            h.setBlock(c.offset(x, -1, z), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "lehr formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        h.assertTrue(!m.frameOffsets().isEmpty(), "framed lehr required");
        var member = m.controllerPos().offset(m.frameOffsets().getFirst());
        h.assertTrue(m.level().isLoaded(member) && m.level().getBlockEntity(member) instanceof FormedPartBlockEntity,
                "loaded formed member required");
        var behaviour = FormBehaviours.of(id).orElseThrow();
        h.assertTrue(behaviour instanceof GlazingLehr, "lehr behaviour not associated");
        var lehr = (GlazingLehr) behaviour;
        var stock = FormedStock.empty(1);
        h.assertTrue(stock.load(new ItemStack(Items.GLASS_PANE, 16), 16) == 16, "feed setup failed");
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        lehr.serverTick(m);
        int period = m.data().getInt("lehr_period");
        h.assertTrue(period >= 3 && m.data().getInt("lehr_work") == 1 && m.data().contains("lehr_paid"), "feed was not paid");
        h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess()).count() == 0, "feed remained");
        for (int target : new int[]{1, (period + 2) / 3, (2 * period + 2) / 3}) {
            for (int i = 0; i < period && m.data().getInt("lehr_work") < target; i++) lehr.serverTick(m);
            h.assertTrue(m.data().getInt("lehr_work") == target, "stage not reached");
            int before = m.data().getInt("lehr_work");
            MachineSettings.set(m, MachineSettings.RUN, 1);
            lehr.serverTick(m);
            h.assertTrue(m.data().getInt("lehr_work") == before && m.data().contains("lehr_paid"), "hold changed paid work");
            MachineSettings.set(m, MachineSettings.RUN, 0);
            lehr.serverTick(m);
            h.assertTrue(m.data().getInt("lehr_work") == before + 1, "release did not advance");
        }
        var gap = m.layout().requiredAir().stream().findFirst().orElseThrow();
        var blocked = m.controllerPos().offset(gap.dx(), gap.dy(), gap.dz());
        h.assertTrue(m.level().isLoaded(blocked) && m.level().getBlockState(blocked).isAir(), "loaded clearance required");
        m.level().setBlockAndUpdate(blocked, Blocks.STONE.defaultBlockState());
        int before = m.data().getInt("lehr_work");
        lehr.serverTick(m);
        h.assertTrue(m.data().getInt("lehr_work") == before && m.data().contains("lehr_paid"), "obstruction changed paid work");
        m.level().removeBlock(blocked, false);
        for (int i = 0; i < period && m.data().getInt("lehr_work") < period; i++) lehr.serverTick(m);
        h.assertTrue(m.data().getInt("lehr_work") == period, "output stage not reached");
        lehr.serverTick(m);
        stock = FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess());
        h.assertTrue(stock.onTable(new ItemStack(Items.GLASS)) == 4 && !m.data().contains("lehr_paid"), "paid batch did not discharge");
        lehr.serverTick(m);
        h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess()).onTable(new ItemStack(Items.GLASS)) == 4, "duplicate discharge");
        h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }
}
