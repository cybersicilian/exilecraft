package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.ContrabandRules;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.trade.TradeRoutes;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.contraband.Contraband;
import com.cybersicilian.exile_commons.world.MarketNews;
import com.cybersicilian.exile_commons.world.MarketNews.Row;
import com.cybersicilian.exile_commons.world.MarketNews.Read;
import com.cybersicilian.exile_commons.world.MarketNews.View;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.rockhound.Assay;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.dusk.CardTopic;
import com.cybersicilian.exile_core.ui.client.dusk.GearCompare;
import com.cybersicilian.exile_core.ui.client.dusk.CardGlyph;
import com.cybersicilian.exile_core.ui.client.dusk.CardPages;
import com.mojang.datafixers.util.Either;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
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
    private static int quantity, requested, received, town;
    private static Key key;
    private static View view;
    private static List<TradeRoutes.Route<Row>> routes = List.of();
    private record Key(ResourceLocation item, boolean cured, int count, int player, String name, ResourceLocation dimension, BlockPos at) {}

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        ticket++;
        key = null;
        routes = List.of();
        view = null;
        next = refresh = 0;
    }

    public static void accept(View result) {
        if (result.ticket() == ticket) {
            view = result;
            routes = TradeRoutes.best(view.rows(), Row::book);
            received = requested;
        }
    }

    @SubscribeEvent
    public static void gather(RenderTooltipEvent.GatherComponents event) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        var stack = event.getItemStack();
        if (p == null || stack.isEmpty() || GearCompare.comparing() || Assay.hidden(Assay.id(stack))
                || stack.has(net.minecraft.core.component.DataComponents.HIDE_TOOLTIP)) return;
        legality(event);
        if (!p.connection.hasChannel(Read.TYPE)) return;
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
            quantity = key.count;
            requested = received = town = 0;
        }
        if (p.tickCount >= next && p.tickCount >= refresh) {
            PacketDistributor.sendToServer(new Read(++ticket, key.item, key.cured, requested));
            next = p.tickCount + 3;
            refresh = p.tickCount + 100;
        }
        if (view == null || view.rows().isEmpty()) return;
        for (Row row : view.rows()) {
            var offer = row.book().buy();
            if (offer != null) CardPages.fact(event, CardTopic.SOURCES, row.name(),
                    offer.volume() + " available · " + Coins.format(offer.price()) + " per " + offer.units());
        }
        if (!routes.isEmpty()) {
            CardPages.fact(event, CardTopic.TRADE_ROUTES, "Gross Gain", "Before travel costs · check your purse");
            for (var route : routes) {
                CardPages.fact(event, CardTopic.TRADE_ROUTES, "+" + Coins.format(route.gross()),
                        route.from().name() + " → " + route.to().name() + " · ×" + route.units()
                        + " · " + Coins.format(route.cost()) + " → " + Coins.format(route.proceeds()));
            }
        }
        int count = view.rows().size();
        int size = Math.clamp((mc.getWindow().getGuiScaledHeight() - 100) / 24, 1, 3);
        int pages = Math.ceilDiv(count, size);
        page %= pages;
        town %= count;
        CardPages.add(event, "exile_commons.market.trading", "Trading", CardGlyph.STALL, 10, () -> {
            var rows = view.rows().subList(page * size, Math.min(count, (page + 1) * size));
            return Either.right(new IconLine(List.of(
                    new MarketTable(mc.font, rows, view.radius(), 0, 0, page + 1, pages))));
        }, code -> {
            int step = direction(code);
            if (pages == 1 || step == 0) return false;
            page = Math.floorMod(page + step, pages);
            town = page * size;
            return true;
        });
        CardPages.add(event, "exile_commons.market.economics", "Economics", CardGlyph.BARS, 20, () -> {
            // Ask for fills only when this page is read. Keep the other pages while a new quote travels.
            if (requested != quantity) {
                requested = quantity;
                ticket++;
                refresh = 0;
            }
            if (received != quantity) return Either.left(net.minecraft.network.chat.Component.literal("…"));
            return Either.right(new IconLine(List.of(new MarketTable(mc.font, List.of(view.rows().get(town)),
                    view.radius(), quantity, nextSize(), town + 1, count))));
        }, code -> {
            if (code == GLFW.GLFW_KEY_SPACE && nextSize() != quantity) {
                quantity = nextSize();
                return true;
            }
            int step = direction(code);
            if (count == 1 || step == 0) return false;
            town = Math.floorMod(town + step, count);
            page = town / size;
            return true;
        });
    }

    /** General charter rules only. Named town bans remain a Smuggling atlas discovery. */
    private static void legality(RenderTooltipEvent.GatherComponents event) {
        var stack = event.getItemStack();
        if (Law.stolen(stack)) CardPages.fact(event, CardTopic.LEGALITY, "Stolen", "Carries an owner’s mark");
        Contraband.grade(stack).ifPresent(grade -> {
            String bans = java.util.Arrays.stream(Charter.Temper.values())
                    .filter(t -> ContrabandRules.bans(Charter.of(t), grade))
                    .map(t -> switch (t) {
                        case STRICT -> "Strict";
                        case FAIR -> "Fair";
                        case LAX -> "Lax";
                        case FREE_PORT -> "Free Port";
                        case LAWLESS -> "Lawless";
                    }).collect(java.util.stream.Collectors.joining(", "));
            CardPages.fact(event, CardTopic.LEGALITY, "Contraband",
                    grade == ContrabandRules.Grade.GRAVE ? "Grave goods" : "Vice");
            CardPages.fact(event, CardTopic.LEGALITY, "Banned By", bans);
            CardPages.fact(event, CardTopic.LEGALITY, "Searches", "Banned goods can be confiscated.");
        });
    }

    private static int direction(int code) {
        return code == GLFW.GLFW_KEY_UP ? -1 : code == GLFW.GLFW_KEY_DOWN ? 1 : 0;
    }

    private static int nextSize() {
        if (quantity == key.count) return key.count == 64 ? MarketNews.MAX_CARGO : 64;
        return quantity == 64 && key.count != MarketNews.MAX_CARGO ? MarketNews.MAX_CARGO : key.count;
    }
}
