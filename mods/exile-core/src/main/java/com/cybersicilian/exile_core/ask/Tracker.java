package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The quest tracker's feed (#2683): about once a second each player's taken asks ({@link Asks#held}) are gathered, and
 * sent when they changed (a new promise, goods now in hand, a new day). The client pins them in the screen's top right
 * corner ({@code ask/client/QuestTracker}).
 */
public final class Tracker {
    /** How many asks one message carries; the tracker shows fewer and counts the rest. */
    static final int MOST = 16;
    private static final int EVERY = 20;
    private static final Map<UUID, String> SENT = new ConcurrentHashMap<>();

    /** Server to client: the day it is, and the asks this player has taken on, in the tracker's order. */
    public record Quests(long today, List<Asks.Held> held) implements CustomPacketPayload {
        public static final Quests NONE = new Quests(0, List.of());
        public static final Type<Quests> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "quests"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Quests> CODEC = StreamCodec.of((buf, q) -> {
            buf.writeLong(q.today());
            buf.writeVarInt(q.held().size());
            for (Asks.Held h : q.held()) write(buf, h);
        }, buf -> {
            long today = buf.readLong();
            int n = Math.min(buf.readVarInt(), MOST);
            List<Asks.Held> held = new ArrayList<>(n);
            for (int i = 0; i < n; i++) held.add(read(buf));
            return new Quests(today, held);
        });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client tracker so this class never loads client code on a server. */
    public static volatile Consumer<Quests> onQuests = q -> {};

    private Tracker() {}

    static void write(RegistryFriendlyByteBuf buf, Asks.Held h) {
        Ask a = h.ask();
        buf.writeVarInt(a.kind().ordinal());
        buf.writeUtf(a.id());
        buf.writeUtf(a.want());
        buf.writeVarInt(a.amount());
        buf.writeVarInt(a.done());
        buf.writeLong(a.due());
        buf.writeVarInt(a.stars());
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, h.giver());
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, h.where());
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, h.icon());
        buf.writeBoolean(h.ready());
    }

    static Asks.Held read(RegistryFriendlyByteBuf buf) {
        Ask.Kind[] kinds = Ask.Kind.values();
        Ask.Kind kind = kinds[Math.floorMod(buf.readVarInt(), kinds.length)];
        Ask a = new Ask(kind, buf.readUtf(), null, null, buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readLong(),
                buf.readVarInt());
        return new Asks.Held(a, ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                buf.readBoolean());
    }

    public static void register(PayloadRegistrar r) {
        QuestPins.register(r);
        r.playToClient(Quests.TYPE, Quests.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onQuests.accept(msg)));
    }

    public static void listen() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % EVERY == 0) update(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            SENT.remove(e.getEntity().getUUID());
            QuestPins.forget(e.getEntity().getUUID());
        });
    }

    private static void update(ServerPlayer player) {
        List<Asks.Held> now = Asks.held(player);
        long today = WorldCalendar.today(player.server);
        QuestPins.update(player, today, now); // before the HUD cap: a summons may be the last row
        if (now.size() > MOST) now = List.copyOf(now.subList(0, MOST));
        String said = signature(today, now);
        if (said.equals(SENT.getOrDefault(player.getUUID(), ""))) return;
        SENT.put(player.getUUID(), said);
        ToClient.send(player, new Quests(today, now));
    }

    /** What the player was last sent, as text: nothing at all when no ask is held, whatever the day. */
    static String signature(long today, List<Asks.Held> held) {
        if (held.isEmpty()) return "";
        StringBuilder s = new StringBuilder().append(today);
        for (Asks.Held h : held) {
            s.append('|').append(h.ask().id()).append(',').append(h.ask().remaining()).append(',').append(h.ready())
                    .append(',').append(h.giver().getString()).append(',').append(h.where().getString());
        }
        return s.toString();
    }
}
