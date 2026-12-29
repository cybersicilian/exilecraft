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

    /** Which Echoes are set in the sky (#3454): bit 0 the Fall, 1 the Chord, 2 the Voice; a fixed star each. */
    public record EchoStars(int mask) implements CustomPacketPayload {
        public static final Type<EchoStars> TYPE = new Type<>(ExileFrontier.id("echo_stars"));
        public static final StreamCodec<ByteBuf, EchoStars> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EchoStars::mask, EchoStars::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The world flags of the three Echoes, in the mask's bit order. */
    public static final String[] ECHO_FLAGS = {"boss/echo_remembered_fall", "boss/echo_broken_chord", "boss/echo_first_voice"};

    /** The mask of the Echoes whose flag {@code set} holds. */
    public static int echoMask(java.util.function.Predicate<String> set) {
        int mask = 0;
        for (int i = 0; i < ECHO_FLAGS.length; i++) {
            if (set.test(ECHO_FLAGS[i])) mask |= 1 << i;
        }
        return mask;
    }

    /** Tells every player which Echoes are set in the sky (one just was). */
    public static void echoStars(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new EchoStars(echoMask(FoundryData.get(server)::hasFlag)));
    }

    public static volatile Consumer<EchoStars> onEchoStars = s -> {};

    /** Set by the client's startup; a server never sets them. */
    public static volatile Consumer<Dazzle> onDazzle = d -> {};
    public static volatile Consumer<Stars> onStars = s -> {};

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1")
                .playToClient(Dazzle.TYPE, Dazzle.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onDazzle.accept(msg)))
                .playToClient(Stars.TYPE, Stars.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onStars.accept(msg)))
                .playToClient(EchoStars.TYPE, EchoStars.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onEchoStars.accept(msg)));
    }

    /** Tells one player's screen of the Glare. */
    static void dazzle(net.minecraft.world.entity.player.Player p, int ticks, boolean tell) {
        if (!tell && com.cybersicilian.exile_core.character.Characters.has(p, "undazzled")) return;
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
            PacketDistributor.sendToPlayer(p, new EchoStars(echoMask(FoundryData.get(p.getServer())::hasFlag)));
        }
    }
}
