package com.cybersicilian.exile_core.gear.client;

import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/** A broken item's icon is grayed under a crack (a jagged line across the slot), drawn over the item. */
public final class BrokenClient implements IItemDecorator {
    private static final int GRAY = 0x99555555, CRACK = 0xFF1A1A1A;
    private static final int[][] CRACK_PIXELS = {{9, 1}, {8, 3}, {7, 4}, {8, 6}, {6, 8}, {7, 9}, {5, 11}, {6, 13}, {4, 14}};

    private BrokenClient() {}

    public static void init(IEventBus modBus) { modBus.addListener(BrokenClient::decorators); }

    static void decorators(RegisterItemDecorationsEvent e) {
        BrokenClient d = new BrokenClient();
        for (Item item : BuiltInRegistries.ITEM) if (item.components().has(net.minecraft.core.component.DataComponents.MAX_DAMAGE)) e.register(item, d);
    }

    @Override
    public boolean render(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        if (!BrokenGear.isBroken(stack)) return false;
        g.fill(x, y, x + 16, y + 16, GRAY);
        for (int[] p : CRACK_PIXELS) g.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 2, CRACK);
        return true;
    }
}
