package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.world.MarketNews;
import com.cybersicilian.exile_commons.world.MarketNews.Read;
import com.cybersicilian.exile_commons.world.MarketNews.View;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.mojang.datafixers.util.Either;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
    private static boolean down, alt;
    private static int quantity, pageSize = 1;
    private static Key key;
    private static View view;
    private record Key(ResourceLocation item, boolean cured, int count, int player, String name, ResourceLocation dimension, BlockPos at) {}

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
                Math.min(stack.getCount(), MarketNews.MAX_CARGO), p.getId(), Characters.name(p), p.level().dimension().location(), p.blockPosition());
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
            quantity = 0;
            alt = false;
        }
        boolean pressed = Screen.hasAltDown();
        if (pressed && !alt) {
            quantity = nextSize();
            ticket++;
            view = null;
            refresh = 0;
        }
        alt = pressed;
        if (p.tickCount >= next && p.tickCount >= refresh) {
            PacketDistributor.sendToServer(new Read(++ticket, key.item, key.cured, quantity));
            next = p.tickCount + 3;
            refresh = p.tickCount + 100;
        }
        if (view == null || view.rows().isEmpty()) return;
        int space = mc.getWindow().getGuiScaledHeight() - event.getTooltipElements().size() * (mc.font.lineHeight + 2);
        int size = quantity > 0 ? 1 : Math.clamp((space - 60) / 24, 1, 3);
        if (size != pageSize) page = page * pageSize / size;
        pageSize = size;
        int pages = Math.ceilDiv(view.rows().size(), size);
        boolean shift = Screen.hasShiftDown();
        if (shift && !down) page++;
        down = shift;
        page %= pages;
        var rows = view.rows().subList(page * size, Math.min(view.rows().size(), (page + 1) * size));
        // A posted offer is executable as written. Keep coins, quantities and navigation out of prose folding
        // and Precision rounding, regardless of how long a translated label is.
        var table = new MarketTable(mc.font, rows, view.radius(), quantity, nextSize(), page + 1, pages);
        event.getTooltipElements().add(Either.right(new IconLine(List.of(table))));
    }

    private static int nextSize() {
        if (quantity == 0) return key.count;
        if (quantity < 64) return 64;
        return quantity < MarketNews.MAX_CARGO ? MarketNews.MAX_CARGO : 0;
    }
}
