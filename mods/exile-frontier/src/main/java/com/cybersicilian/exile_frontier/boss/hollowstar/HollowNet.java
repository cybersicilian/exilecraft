package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Hollow Star's wire (#3200): the Glare's wash on one player's screen, and whether the stars are home (the
 * world flag {@code boss/hollow_star}), which fills the overworld's night sky. The client side
 * ({@code client/HollowStarClient}) fills the hooks in at startup, so this class never loads client code on a server.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class HollowNet {
    private HollowNet() {
    }

    /**
     * The Glare on this player's screen: its {@code tell} (the screen's edge whitens over {@code ticks}, for whoever
     * faces the Star) or its flash (the screen washes 85% white and fades over {@code ticks}).
     */
    public record Dazzle(int ticks, boolean tell) implements CustomPacketPayload {
        public static final Type<Dazzle> TYPE = new Type<>(ExileFrontier.id("hollow_dazzle"));
        public static final StreamCodec<ByteBuf, Dazzle> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Dazzle::ticks, ByteBufCodecs.BOOL, Dazzle::tell, Dazzle::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Whether the Hollow Star has fallen in this world: the stars it kept are home, in every night sky. */
    public record Stars(boolean home) implements CustomPacketPayload {
        public static final Type<Stars> TYPE = new Type<>(ExileFrontier.id("hollow_stars_home"));
        public static final StreamCodec<ByteBuf, Stars> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Stars::home, Stars::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client's startup; a server never sets them. */
    public static volatile Consumer<Dazzle> onDazzle = d -> {};
    public static volatile Consumer<Stars> onStars = s -> {};

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1")
                .playToClient(Dazzle.TYPE, Dazzle.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onDazzle.accept(msg)))
                .playToClient(Stars.TYPE, Stars.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onStars.accept(msg)));
    }

    /** Tells one player's screen of the Glare. */
    static void dazzle(net.minecraft.world.entity.player.Player p, int ticks, boolean tell) {
        if (p instanceof ServerPlayer sp && sp.connection != null) PacketDistributor.sendToPlayer(sp, new Dazzle(ticks, tell));
    }

    /** Tells every player whether the stars are home (the Star just fell, or the flag was cleared). */
    static void starsHome(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new Stars(FoundryData.get(server).hasFlag(HollowStarEntity.FLAG)));
    }

    /** A player joins: their sky is told. */
    static void loggedIn(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getServer() != null) {
            PacketDistributor.sendToPlayer(p, new Stars(FoundryData.get(p.getServer()).hasFlag(HollowStarEntity.FLAG)));
        }
    }
}
