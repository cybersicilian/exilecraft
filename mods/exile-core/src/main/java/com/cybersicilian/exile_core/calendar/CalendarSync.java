package com.cybersicilian.exile_core.calendar;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Today on the calendar and the world day it was sent on, for the client (the calendar's tooltip, and dates on
 * storied items). Sent on login and whenever the calendar day turns.
 */
public record CalendarSync(long day, long worldDay) implements CustomPacketPayload {
    public static final Type<CalendarSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "calendar"));
    public static final StreamCodec<FriendlyByteBuf, CalendarSync> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, CalendarSync::day, ByteBufCodecs.VAR_LONG, CalendarSync::worldDay, CalendarSync::new).cast();
    /** The local player's calendar; {@code null} until the server says. */
    private static volatile CalendarSync client;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void receive(CalendarSync sync) {
        client = sync;
    }

    /** Today's calendar day on this client, if the server has said. */
    public static java.util.OptionalLong clientToday() {
        CalendarSync c = client;
        return c == null ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(c.day);
    }

    /**
     * A world day (overworld day time / 24000) as a calendar day on this client, counted from the last sync; without a
     * sync yet, the world day itself.
     */
    public static long clientDated(long worldDay) {
        CalendarSync c = client;
        return c == null ? worldDay : c.day + (worldDay - c.worldDay);
    }
}
