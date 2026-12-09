package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Alchemy's movement verbs (#1029), which the client owns: the player's own motion and the boat they steer.
 * <ul>
 *   <li>stride: a double-tapped direction key ({@code client/MotionClient}) asks for a {@link Dash}; the server checks
 *       the draught, a second's rest and stamina, then throws the drinker that way.</li>
 *   <li>tailwind: boats go faster ({@code client/MotionClient} pushes the boat the drinker steers) and so do
 *       paragliders ({@code compat/movement/GliderGusts} reads {@link #tailwind}).</li>
 *   <li>sidestep: the drinker strafes half again as fast ({@code client/MotionClient} pushes them sideways while a
 *       left or right key is held on the ground; #972, the crab shell's verb).</li>
 *   <li>soaring: under open sky an updraft rises under the drinker's paraglider ({@code compat/movement/GliderGusts}
 *       reads {@link #soaring}; #2704, Stormbloom's brew).</li>
 * </ul>
 * The client learns which brews its player has through {@link Brews}, sent when the set changes.
 */
public final class MotionVerbs {
    public static final String STRIDE = "stride_draught", TAILWIND = "tailwind_draught", SIDESTEP = "sidestep_draught",
            SOARING = "soaring_draught";
    /** A dash: stamina spent, horizontal speed, lift, and the rest before the next. */
    static final float DASH_STAMINA = 15;
    static final double DASH_SPEED = 1.1, DASH_LIFT = 0.2;
    static final int DASH_REST_TICKS = 20;
    /** Directions a dash takes, relative to where the player faces. */
    public static final byte FORWARD = 0, BACK = 1, LEFT = 2, RIGHT = 3;

    private static final Map<UUID, Long> RESTING_UNTIL = new HashMap<>();
    private static final Map<UUID, Set<String>> SENT = new HashMap<>();
    /** The local player's active brews (client side); empty until the server says. */
    private static volatile Set<String> client = Set.of();

    private MotionVerbs() {}

    /** Client to server: a double-tapped direction. */
    public record Dash(byte dir) implements CustomPacketPayload {
        public static final Type<Dash> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stride_dash"));
        public static final StreamCodec<FriendlyByteBuf, Dash> CODEC = StreamCodec.composite(ByteBufCodecs.BYTE, Dash::dir, Dash::new).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the ids of the player's active brews. */
    public record Brews(List<String> ids) implements CustomPacketPayload {
        public static final Type<Brews> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "active_brews"));
        public static final StreamCodec<FriendlyByteBuf, Brews> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Brews::ids, Brews::new).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Brews.TYPE, Brews.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> client = Set.copyOf(msg.ids())))
                .playToServer(Dash.TYPE, Dash.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) dash(p, msg.dir());
                })));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) sync(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            RESTING_UNTIL.remove(e.getEntity().getUUID());
            SENT.remove(e.getEntity().getUUID());
        });
    }

    /** Whether the local player has this brew active (client side). */
    public static boolean clientHas(String id) { return client.contains(id); }

    /** Whether a paraglider rides an updraft of its own under open sky (#2704). */
    public static boolean soaring(Player p) { return p instanceof ServerPlayer sp && AlchemyEffects.level(sp, SOARING) > 0; }

    /** Whether a paraglider rides the tailwind. */
    public static boolean tailwind(Player p) { return p instanceof ServerPlayer sp && AlchemyEffects.level(sp, TAILWIND) > 0; }

    /** A stride dash; false when the draught, the rest or the stamina says no. */
    static boolean dash(ServerPlayer p, byte dir) {
        if (AlchemyEffects.level(p, STRIDE) <= 0 || p.isPassenger() || p.isFallFlying() || p.isSpectator()) return false;
        long now = p.serverLevel().getGameTime();
        if (RESTING_UNTIL.getOrDefault(p.getUUID(), 0L) > now || !Stamina.spend(p, DASH_STAMINA)) return false;
        RESTING_UNTIL.put(p.getUUID(), now + DASH_REST_TICKS);
        Vec3 way = direction(p.getYRot(), dir).scale(DASH_SPEED);
        p.setDeltaMovement(way.x, Math.max(p.getDeltaMovement().y, DASH_LIFT), way.z);
        p.hurtMarked = true;   // the client owns its player's motion: send the dash
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.6f, 1.4f);
        return true;
    }

    /** The unit vector a direction points for a player facing {@code yaw}. */
    static Vec3 direction(float yaw, byte dir) {
        double r = Math.toRadians(yaw + switch (dir) { case BACK -> 180; case LEFT -> -90; case RIGHT -> 90; default -> 0; });
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    private static void sync(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        Set<String> ids = new java.util.TreeSet<>();
        for (AlchemyData.Active a : AlchemyEffects.data(p).active()) if (a.untilTick() > now) ids.add(a.id());
        if (ids.equals(SENT.get(p.getUUID()))) return;
        if (ToClient.send(p, new Brews(List.copyOf(ids)))) SENT.put(p.getUUID(), ids);
    }
}
