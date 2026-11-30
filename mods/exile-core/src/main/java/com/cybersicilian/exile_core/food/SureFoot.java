package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * No slipping on ice (#827): the {@code sure_foot} table effect or the Sure-Footed feat caps the ground's friction at
 * ordinary ground's. A player's own movement runs on their client, which knows neither, so the server sends the
 * player whether they are sure-footed whenever it changes (checked once a second) and {@code mixin/SureFootMixin}
 * caps the friction {@code LivingEntity.travel} reads for the local player.
 */
public final class SureFoot {
    public static final String FEAT = "sure_footed";
    /** Ordinary ground's friction; ice is 0.98, blue ice 0.989. */
    public static final float GROUND = 0.6F;

    private static final Map<UUID, Boolean> SENT = new ConcurrentHashMap<>();
    /** Client side: whether the local player is sure-footed (set by {@link Sync}). */
    private static volatile boolean clientActive;

    private SureFoot() {}

    /** Server to client: whether the player is sure-footed now. */
    public record Sync(boolean active) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sure_foot"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> buf.writeBoolean(s.active), buf -> new Sync(buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> clientActive = msg.active())));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.tickCount % 20 == 3) tick(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** Whether the table effect or the feat keeps this player's feet. */
    public static boolean active(ServerPlayer player) {
        return TableEffects.has(player, TableEffects.SURE_FOOT) || ExileSkills.hasFeat(player, FEAT);
    }

    private static void tick(ServerPlayer player) {
        boolean now = active(player);
        if (!Boolean.valueOf(now).equals(SENT.put(player.getUUID(), now))) ToClient.send(player, new Sync(now));
    }

    /** The friction {@code entity} moves on: capped at {@link #GROUND} for a sure-footed local player. */
    public static float friction(LivingEntity entity, float friction) {
        return clientActive && entity instanceof Player p && p.isLocalPlayer() ? Math.min(friction, GROUND) : friction;
    }
}
