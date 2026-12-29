package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import com.cybersicilian.exile_commons.world.MarketNews.Read;
import com.cybersicilian.exile_commons.world.MarketNews.View;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.ExileFood;
import com.mojang.datafixers.util.Either;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Read only rendered cards. Search indexes and recipe scans must never ask for every item in the pack. */
@EventBusSubscriber(modid = ExileCommons.MOD_ID, value = Dist.CLIENT)
public final class MarketCards {
    private MarketCards() {}
    private static int ticket, next, refresh, page, lastTick;
    private static boolean down;
    private static Key key;
    private static View view;
    private record Key(ResourceLocation item, boolean cured, int player, String name, ResourceLocation dimension, BlockPos at) {}

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        ticket++;
        key = null;
        view = null;
        next = refresh = 0;
    }

    public static void accept(View result) {
        if (result.ticket() == ticket) view = result;
    }

    @SubscribeEvent
    public static void gather(RenderTooltipEvent.GatherComponents event) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        var stack = event.getItemStack();
        if (p == null || stack.isEmpty() || !p.connection.hasChannel(Read.TYPE)) return;
        var current = new Key(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.has(ExileFood.CURED.get()),
                p.getId(), Characters.name(p), p.level().dimension().location(), p.blockPosition());
        if (p.tickCount < lastTick || p.tickCount - lastTick > 100) {
            key = null;
            next = 0;
        }
        lastTick = p.tickCount;
        if (!current.equals(key)) {
            if (key != null && current.player != key.player) next = 0;
            key = current;
            ticket++;
            view = null;
            page = refresh = 0;
            down = Screen.hasShiftDown();
        }
        if (p.tickCount >= next && p.tickCount >= refresh) {
            PacketDistributor.sendToServer(new Read(++ticket, key.item, key.cured));
            next = p.tickCount + 3;
            refresh = p.tickCount + 100;
        }
        if (view == null || view.rows().isEmpty()) return;
        int size = Math.clamp((mc.getWindow().getGuiScaledHeight() / mc.font.lineHeight
                - event.getTooltipElements().size() - 5) / 2, 1, 3);
        int pages = Math.ceilDiv(view.rows().size(), size);
        boolean shift = Screen.hasShiftDown();
        if (shift && !down) page++;
        down = shift;
        page %= pages;
        var header = tr("news", view.radius()).withStyle(ChatFormatting.GOLD);
        if (pages > 1) header.append("  ").append(tr("page", page + 1, pages).withStyle(ChatFormatting.GRAY));
        event.getTooltipElements().add(Either.left(header));
        for (int i = page * size; i < Math.min(view.rows().size(), (page + 1) * size); i++) {
            var row = view.rows().get(i);
            event.getTooltipElements().add(Either.left(tr("town", row.name(), row.distance()).withStyle(ChatFormatting.WHITE)));
            MutableComponent line = Component.empty();
            if (row.book().buy() != null) line.append(side("buy", row.book().buy(), ChatFormatting.AQUA));
            if (row.book().sell() != null) {
                if (row.book().buy() != null) line.append("  ");
                line.append(side("sell", row.book().sell(), ChatFormatting.GREEN));
            }
            event.getTooltipElements().add(Either.left(line));
        }
    }

    private static MutableComponent side(String key, Lot lot, ChatFormatting color) {
        return tr(key, lot.units(), Coins.format(lot.price())).withStyle(color).append(" ")
                .append(tr(lot.lots() == 1 ? "lot" : "lots", lot.lots()).withStyle(ChatFormatting.GRAY));
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("exile_commons.market." + key, args);
    }
}
