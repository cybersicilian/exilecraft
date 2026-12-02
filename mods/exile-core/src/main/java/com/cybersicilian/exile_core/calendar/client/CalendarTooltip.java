package com.cybersicilian.exile_core.calendar.client;

import com.cybersicilian.exile.rules.calendar.CalendarDate;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile_core.calendar.CalendarSync;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Serene Seasons' calendar (an Act 0 paper calendar, docs/calendar.md) reads as the reckoning: the day and month, the
 * year of the Fall, what the month is for, and the next feast. Its twelve pictures already change with the
 * sub-season, which is the month, so the page and the picture agree.
 */
public final class CalendarTooltip {
    private static final ResourceLocation CALENDAR = ResourceLocation.fromNamespaceAndPath("sereneseasons", "calendar");

    private CalendarTooltip() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, CalendarTooltip::onTooltip);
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
    }

    private static String capitalized(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
