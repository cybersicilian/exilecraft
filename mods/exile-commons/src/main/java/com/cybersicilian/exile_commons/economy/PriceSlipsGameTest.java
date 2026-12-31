package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.shop.PriceSlip;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PriceSlipsGameTest {
    private PriceSlipsGameTest() {}

    @GameTest(template = "empty", batch = "pack_materials")
    public static void copyOnlyOntoBlankSheets(GameTestHelper h) {
        var p = MockPlayers.join(h, "slip_stock");
        try {
            var loose = p.getInventory();
            loose.clearContent();
            var letter = new ItemStack(Items.PAPER);
            letter.set(DataComponents.CUSTOM_NAME, Component.literal("Letter"));
            loose.setItem(0, letter);
            var pack = new ItemStackHandler(2);
            var reserved = new ItemStack(RoleMaterials.PARCHMENT.get());
            reserved.set(DataComponents.CUSTOM_NAME, Component.literal("Deed"));
            pack.setStackInSlot(0, reserved);
            h.assertTrue(PriceSlips.takeSheet(loose, pack).isEmpty(), "spent a document");
            pack.setStackInSlot(1, new ItemStack(RoleMaterials.PARCHMENT.get(), 2));
            loose.setItem(1, new ItemStack(Items.PAPER));
            h.assertTrue(PriceSlips.takeSheet(loose, pack).is(Items.PAPER) && loose.getItem(1).isEmpty()
                    && pack.getStackInSlot(1).getCount() == 2, "use a loose sheet first");
            var prices = new PriceSlip("Ferry", 1, List.of());
            var slip = prices.writeOn(PriceSlips.takeSheet(loose, pack));
            h.assertTrue(slip.is(RoleMaterials.PARCHMENT.get()) && pack.getStackInSlot(1).getCount() == 1,
                    "write on one plain parchment without changing its material");
            loose.setItem(1, slip);
            h.assertTrue(PriceSlips.takeSheet(loose, null).isEmpty(), "a finished slip cannot be reused");
            h.assertTrue(loose.getItem(0) == letter && pack.getStackInSlot(0) == reserved, "keep both originals");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
