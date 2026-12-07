package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.ExileCore;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server to client: the room the player stands in (Ian, 2026-12-06: "that 'interior room' display that tells you what
 * room you're in, what capabilities it has, who owns it"). {@link RoomCards} works it out and sends it when it changes;
 * the room panel ({@code house/client/RoomPanel}) draws it. {@link #NONE} when they stand in no closed room.
 *
 * @param key   which room, never 0 for a room (its lowest cell)
 * @param room  the room typer's id ("kitchen", "unknown")
 * @param owner the line that says whose it is
 * @param facts what the room does, from every {@link RoomFacts.Source}, in their order
 */
public record RoomCard(long key, String room, Component owner, List<Fact> facts) implements CustomPacketPayload {
    public static final RoomCard NONE = new RoomCard(0, "", Component.empty(), List.of());
    public static final Type<RoomCard> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "room_card"));

    /** How a fact reads: plain, something the room gives, or something it lacks. */
    public enum Tone {
        PLAIN, GOOD, LACK;

        static final StreamCodec<ByteBuf, Tone> CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, 3)], Tone::ordinal);
    }

    /**
     * One thing the room does or lacks: an item drawn as its icon, a short figure beside it on the folded card ("9°",
     * "3/4"), and the plain line the open card shows.
     */
    public record Fact(ResourceLocation icon, String figure, Component line, Tone tone) {
        public static final StreamCodec<ByteBuf, Fact> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Fact::icon,
                ByteBufCodecs.STRING_UTF8, Fact::figure,
                ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC, Fact::line,
                Tone.CODEC, Fact::tone,
                Fact::new);

        public static Fact of(String icon, String figure, Component line, Tone tone) {
            return new Fact(ResourceLocation.parse(icon), figure, line, tone);
        }
    }

    public static final StreamCodec<ByteBuf, RoomCard> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, RoomCard::key,
            ByteBufCodecs.STRING_UTF8, RoomCard::room,
            ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC, RoomCard::owner,
            Fact.CODEC.apply(ByteBufCodecs.list()), RoomCard::facts,
            RoomCard::new);

    public RoomCard {
        facts = List.copyOf(facts);
    }

    public boolean none() { return key == 0; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** The client's: the last card told, and when it last changed (wall-clock ms) so the panel opens afresh. */
    private static volatile RoomCard current = NONE;
    private static volatile long changedAt;

    public static RoomCard current() { return current; }

    public static long changedAt() { return changedAt; }

    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    static final class Net {
        private Net() {}

        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent e) {
            e.registrar("1").playToClient(TYPE, CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (!msg.equals(current)) changedAt = System.currentTimeMillis();
                current = msg;
            }));
        }
    }
}
