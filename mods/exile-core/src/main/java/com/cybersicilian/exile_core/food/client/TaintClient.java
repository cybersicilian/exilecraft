package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.food.ExileFood;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The tell on food that carries mercury or arsenic (#981; Ian, 2026-11-30: "yes, with a tell", no hidden traps). A
 * tainted stack's icon takes a sickly olive wash, stronger the more it carries, and a speck in its corner; its tooltip
 * says it is tainted and, with Shift held (the assay), how many units of each metal it carries.
 */
public final class TaintClient implements IItemDecorator {
    /** The wash's colour (RGB) and its alpha at the lightest load and at most. */
    private static final int WASH = 0x7A9A30, SPECK = 0xFF8FB43A, ALPHA_MIN = 0x28, ALPHA_MAX = 0x70, ALPHA_PER_UNIT = 6;
    private static final TextColor SICKLY = TextColor.fromRgb(0x9AB04A);

    private TaintClient() {}

    static void init(IEventBus modBus) {
        modBus.addListener(TaintClient::decorators);
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, TaintClient::onTooltip);
    }

    /** Every item: kegs, dishes, fish and crops all carry the load, and a stack without it costs one lookup. */
    static void decorators(RegisterItemDecorationsEvent e) {
        TaintClient d = new TaintClient();
        for (Item item : BuiltInRegistries.ITEM) e.register(item, d);
    }

    static Toxins.Load load(ItemStack stack) {
        Toxins.Load l = stack.get(ExileFood.TOXINS.get());
        return l == null ? Toxins.Load.NONE : l;
    }

    @Override
    public boolean render(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        Toxins.Load l = load(stack);
        if (l.clean()) return false;
        int alpha = Math.min(ALPHA_MAX, ALPHA_MIN + ALPHA_PER_UNIT * l.total());
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 180);   // over the item (about z 150), under the count (z 200)
        g.fill(x, y, x + 16, y + 16, alpha << 24 | WASH);
        g.fill(x + 1, y + 1, x + 3, y + 3, SPECK);
        pose.popPose();
        return true;
    }

    static void onTooltip(ItemTooltipEvent event) {
        Toxins.Load l = load(event.getItemStack());
        if (l.clean()) return;
        List<Component> tip = event.getToolTip();
        tip.add(Component.translatable("exile_core.food.tainted").withStyle(s -> s.withColor(SICKLY)));
        if (Screen.hasShiftDown()) {
            tip.add(Component.translatable("exile_core.food.tainted.figures", l.mercury(), l.arsenic()).withStyle(ChatFormatting.GRAY));
        }
    }
}
