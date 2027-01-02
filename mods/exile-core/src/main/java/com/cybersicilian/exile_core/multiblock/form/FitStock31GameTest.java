package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock31GameTest {
    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fit_stock31")
    public static void withdrawFeedWhileClearanceBlocked(GameTestHelper h) {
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
        var feed = new ItemStack(Items.GLASS_PANE, 16);
        h.assertTrue(stock.load(feed, 64) == 16 && feed.isEmpty(), "feed not loaded");
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        var gap = m.layout().requiredAir().stream().findFirst().orElseThrow();
        var blocked = m.controllerPos().offset(gap.dx(), gap.dy(), gap.dz());
        h.assertTrue(m.level().isLoaded(blocked) && m.level().getBlockState(blocked).isAir(), "loaded clearance required");
        m.level().setBlockAndUpdate(blocked, Blocks.STONE.defaultBlockState());
        lehr.serverTick(m);
        stock = FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess());
        h.assertTrue(stock.count() == 16 && m.data().getInt("lehr_work") == 0 && !m.data().contains("lehr_paid"), "blocked lehr consumed feed");
        var withdrawn = stock.take(0);
        h.assertTrue(withdrawn.is(Items.GLASS_PANE) && withdrawn.getCount() == 16, "withdrawal changed feed");
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        lehr.serverTick(m);
        m.level().removeBlock(blocked, false);
        for (int i = 0; i < 100; i++) lehr.serverTick(m);
        stock = FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess());
        h.assertTrue(stock.total() == 0 && stock.made() == 0 && m.data().getInt("lehr_work") == 0
                && !m.data().contains("lehr_paid"), "empty lehr fabricated work or stock");
        h.assertTrue(withdrawn.getCount() == 16, "withdrawn feed changed");
        h.assertTrue(stock.load(withdrawn, 64) == 16 && withdrawn.isEmpty(), "feed not restored");
        stock.write(m.data(), "stroke_stock", m.level().registryAccess());
        lehr.serverTick(m);
        int period = m.data().getInt("lehr_period");
        h.assertTrue(period >= 3 && m.data().getInt("lehr_work") == 1 && m.data().contains("lehr_paid"), "restored feed not paid");
        for (int i = 0; i < period + 1; i++) lehr.serverTick(m);
        stock = FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess());
        h.assertTrue(stock.total() == 0 && stock.made() == 4 && stock.onTable(new ItemStack(Items.GLASS)) == 4
                && !m.data().contains("lehr_paid"), "restored feed did not yield exactly four glass");
        lehr.serverTick(m);
        h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, m.level().registryAccess()).made() == 4, "duplicate output");
        h.succeed();
    }
}
