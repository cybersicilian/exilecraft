package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MachineShopFlowAppearanceGameTest {
    private MachineShopFlowAppearanceGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="machine_shop", timeoutTicks=100)
    public static void rackStockPersistsVisuallyWhenBlockedAndBinsExtractExactly(GameTestHelper h) {
        var f = FormGameTest.build(h, MachineShop.ID, FormGameTest.hammer());
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(f.controller().offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, f.controller(), f.hammer()) == FormService.Outcome.FORMED, "shop formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(f.controller());
        var stockDress = m.body().look().dress().stream()
                .filter(d -> d.model().equals("exile_core:formed/machine_shop_stock"))
                .findFirst().orElseThrow();
        var s = MachineShop.stock(m);
        s.load(new ItemStack(Items.IRON_INGOT, 3), MachineShop.rackCap(m));
        s.lay(new ItemStack(Items.IRON_NUGGET, 5));
        MachineShop.save(m, s);
        h.assertTrue(stockDress.shows(MachinePanel.Kind.BLOCKED, m.data(), 0), "blocked rack must remain visible");
        var bins = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                m.controllerPos().offset(1, 0, 0), Direction.UP);
        h.assertTrue(bins != null, "bins capability");
        h.assertTrue(bins.extractItem(0, 2, true).getCount() == 2 && MachineShop.stock(m).made() == 5,
                "simulation changed bins");
        h.assertTrue(bins.extractItem(0, 2, false).getCount() == 2 && MachineShop.stock(m).made() == 3,
                "partial extraction did not debit exactly two");
        h.assertTrue(bins.extractItem(0, 64, false).getCount() == 3 && MachineShop.stock(m).made() == 0,
                "final extraction did not empty bins");
        s = MachineShop.stock(m);
        s.clearBed();
        MachineShop.save(m, s);
        h.assertFalse(stockDress.shows(MachinePanel.Kind.WORKING, m.data(), 0), "empty rack must not render stock");
        h.succeed();
    }
}
