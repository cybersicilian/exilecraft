package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund31GameTest {
    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fit_refund_31")
    public static void paidLehrRefundsOnce(GameTestHelper h) {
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
        stock.lay(new ItemStack(Items.GLASS_PANE, 16));
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        lehr.serverTick(m);
        h.assertTrue(m.data().getInt("lehr_work") == 1 && m.data().contains("lehr_paid"), "input not paid");
        h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess())
                .onTable(new ItemStack(Items.GLASS_PANE)) == 0, "paid input remained in stock");
        var area = new AABB(m.controllerPos()).inflate(2);
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "unexpected initial drops");
        lehr.unforming(m);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, area);
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(Items.GLASS_PANE)
                && drops.getFirst().getItem().getCount() == 16, "expected one paid pane stack");
        h.assertTrue(!m.data().contains("lehr_paid") && !m.data().contains("lehr_work")
                && !m.data().contains("lehr_period"), "paid state not neutralized");
        lehr.unforming(m);
        drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, area);
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(Items.GLASS_PANE)
                && drops.getFirst().getItem().getCount() == 16, "duplicate refund");
        h.assertTrue(!m.data().contains("lehr_paid") && !m.data().contains("lehr_work")
                && !m.data().contains("lehr_period"), "repeat changed neutral state");
        h.succeed();
    }
}
