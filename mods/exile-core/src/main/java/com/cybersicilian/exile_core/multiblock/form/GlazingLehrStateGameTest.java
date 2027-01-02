package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Source fixture for the framed lehr's blocked paid output and retry. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GlazingLehrStateGameTest {
    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="glazing_lehr_state")
    public static void paidOutputReportsBlockedAndRetries(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:glazing_lehr");
        var f = FormGameTest.build(h, id, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:brass_machine_frame"));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 0; z++)
            h.setBlock(c.offset(x, -1, z), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "lehr formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        h.assertTrue(!m.frameOffsets().isEmpty(), "framed lehr required");
        var lehr = (GlazingLehr) FormTable.INSTANCE.process(id).orElseThrow();
        var stock = FormedStock.empty(1);
        stock.lay(FormGameTest.fullStack(Items.STICK));
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        m.data().putInt("lehr_work", 70);
        m.data().putInt("lehr_period", 70);
        m.data().put("lehr_paid", new ItemStack(Items.GLASS_PANE, 16).save(m.level().registryAccess()));
        h.assertTrue(lehr.state(m).kind() == MachinePanel.Kind.BLOCKED, "full table must report blocked");
        lehr.serverTick(m);
        h.assertTrue(m.data().getInt("lehr_work") == 70 && m.data().contains("lehr_paid"), "blocked output lost paid batch");
        stock.lift(-1);
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        lehr.serverTick(m);
        stock = FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess());
        h.assertTrue(stock.onTable(new ItemStack(Items.GLASS)) == 4 && !m.data().contains("lehr_paid"), "retry did not deliver exactly once");
        lehr.serverTick(m);
        h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess())
                .onTable(new ItemStack(Items.GLASS)) == 4, "duplicate output");
        h.succeed();
    }
}
