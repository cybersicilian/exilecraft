package com.cybersicilian.exile_core.calendar.client;

import com.cybersicilian.exile.rules.calendar.CalendarDate;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.calendar.CalendarSync;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Serene Seasons' calendar (an Act 0 paper calendar, docs/calendar.md) reads as the reckoning: the day and month, the
 * year of the Fall, what the month is for, and the next feast. Its twelve pictures already change with the
 * sub-season, which is the month, so the page and the picture agree. Last comes the next turn of season where the
 * holder stands (#2236, docs/seasons.md § P2): the south's own season in the south, none in the deep tropics, drawn
 * with the season's icon first (Icons before words; Alt gives the words).
 */
public final class CalendarTooltip {
    private static final ResourceLocation CALENDAR = ResourceLocation.fromNamespaceAndPath("sereneseasons", "calendar");
    private static final ResourceLocation COLD = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ledger/harm/cold");
    private static final int GRAY = 0xFFAAAAAA;

    private CalendarTooltip() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, CalendarTooltip::onTooltip);
        NeoForge.EVENT_BUS.addListener(RenderTooltipEvent.GatherComponents.class, CalendarTooltip::icons);
    }

    private static void onTooltip(ItemTooltipEvent e) {
        if (!CALENDAR.equals(BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()))) return;
        OptionalLong today = CalendarSync.clientToday();
        List<Component> out = e.getToolTip();
        if (today.isEmpty()) {
            out.add(Component.translatable("tooltip.exile_core.calendar.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        long day = today.getAsLong();
        Reckoning r = WorldCalendar.reckoning();
        CalendarDate d = r.date(day);
        out.add(Component.translatable("tooltip.exile_core.calendar.date", Reckoning.ordinal(d.day()),
                r.months().get(d.month()).name()).withStyle(ChatFormatting.GOLD));
        out.add(Component.literal(capitalized(r.yearName(d.year()))).withStyle(ChatFormatting.GRAY));
        out.add(Component.literal(r.months().get(d.month()).work()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        r.next(day).ifPresent(next -> {
            long in = next.inDays(day);
            MutableComponent line = in == 0
                    ? Component.translatable("tooltip.exile_core.calendar.feast_today", next.feast().name(), next.feast().about())
                    : in == 1
                    ? Component.translatable("tooltip.exile_core.calendar.feast_tomorrow", next.feast().name())
                    : Component.translatable("tooltip.exile_core.calendar.feast_next", next.feast().name(), in);
            out.add(line.withStyle(in == 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        });
        Component season = seasonLine(e.getEntity());
        if (season != null) out.add(season);
    }

    /** The next-season line, drawn as the coming season's icon and then its words. */
    private static void icons(RenderTooltipEvent.GatherComponents e) {
        if (!CALENDAR.equals(BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()))) return;
        Player player = Minecraft.getInstance().player;
        Component words = seasonLine(player);
        if (words == null || player == null) return;
        Optional<LocalSeason.Turn> turn = turn(player);
        Piece icon = icon(turn.map(LocalSeason.Turn::season).orElse(Season.SUMMER));
        IconLine.swap(e.getTooltipElements(), words, List.of(icon, Piece.gap(2), Piece.text(words, GRAY)));
    }

    /**
     * "Winter comes in 9 days, with Frost": the next turn of season where {@code player} stands, from
     * {@link LocalSeasons}; "Summer all year here" where it never turns. Null before the calendar is known.
     */
    private static @Nullable Component seasonLine(@Nullable Player player) {
        if (player == null || CalendarSync.clientToday().isEmpty()) return null;
        Optional<LocalSeason.Turn> turn = turn(player);
        if (turn.isEmpty()) {
            return Component.translatable("tooltip.exile_core.calendar.season_never").withStyle(ChatFormatting.GRAY);
        }
        LocalSeason.Turn t = turn.get();
        String season = capitalized(t.season().id());
        String month = WorldCalendar.reckoning().months().get(t.month()).name();
        long in = Math.max(1, (long) Math.ceil(t.days() - 1e-6));
        MutableComponent line = in == 1
                ? Component.translatable("tooltip.exile_core.calendar.season_tomorrow", season, month)
                : Component.translatable("tooltip.exile_core.calendar.season_next", season, in, month);
        return line.withStyle(ChatFormatting.GRAY);
    }

    private static Optional<LocalSeason.Turn> turn(Player player) {
        double latitude = LocalSeasons.latitude(player.level(), player.getX(), player.getZ());
        return LocalSeason.nextTurn(LocalSky.dayOfYear(player.level()), latitude);
    }

    private static Piece icon(Season season) {
        return switch (season) {
            case SPRING -> Piece.small(new ItemStack(Items.WHEAT_SEEDS));
            case SUMMER -> Piece.small(new ItemStack(Items.SUNFLOWER));
            case AUTUMN -> Piece.small(new ItemStack(Items.APPLE));
            case WINTER -> Piece.sprite(COLD, 8, 8);
        };
    }

    private static String capitalized(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
