package com.cybersicilian.exile.compat.filters;

import com.simibubi.create.content.logistics.filter.AbstractFilterScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Keep Create's slot handling, ghost ingredients, keyboard navigation and editor controls. */
public final class FilterTabs {
    private FilterTabs() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(FilterTabs::init);
        NeoForge.EVENT_BUS.addListener(FilterTabs::tooltip);
    }

    private static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractFilterScreen<?> screen)) return;
        var menu = screen.getMenu();
        ItemStack stack = menu.contentHolder;
        if (!FilterMode.supported(stack)) return;
        var client = Minecraft.getInstance();
        FilterMode selected = FilterMode.of(stack);
        int width = 0;
        for (FilterMode mode : FilterMode.values())
            if (mode.available(stack)) width += client.font.width(mode.label()) + 19;
        int x = screen.getGuiLeft() + (screen.getXSize() - width) / 2;
        int height = Math.min(18, screen.getGuiTop() - 2);
        boolean side = height < 12;
        int y = Math.max(0, screen.getGuiTop() - height - 3);
        if (side) y = 3;
        for (FilterMode mode : FilterMode.values()) {
            if (!mode.available(stack)) continue;
            boolean current = mode == selected;
            var label = current ? Component.literal("✓ ").append(mode.label()) : mode.label();
            int size = client.font.width(mode.label()) + 18;
            Component hint = mode.help();
            if (side) {
                // At the largest GUI scale there is only a narrow gutter beside the native slots.
                hint = mode.label().copy().append(" — ").append(hint);
                label = Component.literal((current ? "✓" : "") + mode.label().getString().substring(0, 1));
                size = 23;
            }
            var tab = Button.builder(label, button -> {
                if (client.gameMode != null && client.screen == screen && menu.getCarried().isEmpty())
                    client.gameMode.handleInventoryButtonClick(menu.containerId, mode.button);
            }).bounds(side ? 2 : x, y, size, side ? 18 : height).tooltip(Tooltip.create(hint)).build();
            tab.active = !current;
            event.addListener(tab);
            if (side) y += 19;
            else x += size + 1;
        }
    }

    private static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!FilterMode.supported(stack) || event.getToolTip().isEmpty()) return;
        event.getToolTip().add(1, FilterMode.of(stack).label().copy().withStyle(ChatFormatting.AQUA));
    }
}
