package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Marks over the heads of people who have something for you (#1811): a coin for a shop, "!" for a quest, "?" for a
 * quest you can hand in. Each player sees their own. Mods say who is marked with {@link #register}; about once a second
 * the {@link Talker}s near each player are asked about, and what changed is sent.
 */
public final class Marks {
    /** In rising order: a person shows the highest of what their sources say. ALARM: a red "!", they saw your crime (docs/crime/law.md). */
    public enum Mark { NONE, SHOP, OFFER, READY, ALARM }

    /** Says how {@code who} is marked for {@code player}; server side, about once a second for each person in range. */
    @FunctionalInterface
    public interface Source {
        Mark of(ServerPlayer player, Entity who);
    }

    /** Server to client: everyone marked near this player, by entity id, as a {@link Mark} ordinal. */
    public record Near(Map<Integer, Integer> marks) implements CustomPacketPayload {
        public static final Type<Near> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "marks"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Near> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.VAR_INT, ByteBufCodecs.VAR_INT), Near::marks, Near::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static final double RANGE = 32;
    private static final int EVERY = 20;
    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();
    private static final Map<UUID, Map<Integer, Integer>> SENT = new ConcurrentHashMap<>();

    /** Set by the client renderer so this class never loads client code on a server. */
    public static volatile Consumer<Near> onNear = n -> {};

    private Marks() {}

    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** The highest of {@code marks}, {@link Mark#NONE} when there are none. */
    public static Mark strongest(Iterable<Mark> marks) {
        Mark best = Mark.NONE;
        for (Mark m : marks) if (m.compareTo(best) > 0) best = m;
        return best;
    }

    static void init(PayloadRegistrar r) {
        r.playToClient(Near.TYPE, Near.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onNear.accept(msg)));
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % EVERY == 0) update(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    private static void update(ServerPlayer player) {
        if (SOURCES.isEmpty()) return;
        Map<Integer, Integer> now = new HashMap<>();
        for (LivingEntity who : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(RANGE), w -> w instanceof Talker && w.isAlive())) {
            List<Mark> said = new ArrayList<>();
            for (Source s : SOURCES) said.add(s.of(player, who));
            Mark m = strongest(said);
            if (m != Mark.NONE) now.put(who.getId(), m.ordinal());
        }
        if (now.equals(SENT.getOrDefault(player.getUUID(), Map.of()))) return;
        SENT.put(player.getUUID(), now);
        ToClient.send(player, new Near(now));
    }
}
