package com.cybersicilian.exile_core.adrenaline;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Adrenaline (Exile Core, #184): the harder Resonance modes' player meter. While the {@link #RULE} game rule is on
 * (Exile Frontier turns it on in Dissonant and Hollow worlds), the meter fills while you stay within reach of a
 * boss ({@code #c:bosses}) and drains when you leave or die. Full, it buys one burst dodge: a dash in the way you
 * face, through any hit for one second. It is a verb, not a damage bonus.
 */
public final class Adrenaline {
    /** The game rule that turns Adrenaline on. */
    public static final GameRules.Key<GameRules.BooleanValue> RULE = GameRules.register("exileAdrenaline",
            GameRules.Category.PLAYER, GameRules.BooleanValue.create(false));
    static final double BOSS_RANGE = 40.0;
    /** Fills in about 30 seconds near a boss, drains in about 60 away from one; checked every 10 ticks. */
    static final float FILL = 1.0F / 60.0F;
    static final float DRAIN = 1.0F / 120.0F;
    static final int DODGE_TICKS = 20;

    private static final Map<UUID, Float> LEVEL = new HashMap<>();
    private static final Map<UUID, Long> DODGING_UNTIL = new HashMap<>();
    private static final Map<UUID, Float> SENT = new HashMap<>();

    private Adrenaline() {}

    /** Server to client: the meter, 0 to 1, and whether the rule is on. */
    public record Sync(float level, boolean enabled) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "adrenaline"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> { buf.writeFloat(s.level); buf.writeBoolean(s.enabled); },
                buf -> new Sync(buf.readFloat(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: spend a full meter on a dodge. */
    public record Dodge() implements CustomPacketPayload {
        public static final Type<Dodge> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "adrenaline_dodge"));
        public static final StreamCodec<FriendlyByteBuf, Dodge> CODEC = StreamCodec.unit(new Dodge());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientState.set(msg)))
                .playToServer(Dodge.TYPE, Dodge.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) dodge(player);
                })));
        NeoForge.EVENT_BUS.addListener(Adrenaline::tick);
        NeoForge.EVENT_BUS.addListener(Adrenaline::died);
        NeoForge.EVENT_BUS.addListener(Adrenaline::incoming);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            LEVEL.remove(id);
            DODGING_UNTIL.remove(id);
            SENT.remove(id);
        });
    }

    private static java.util.function.Predicate<ServerPlayer> quickFill = p -> false;

    /** Who builds adrenaline twice as fast (the adrenal flask, #718); each source adds its own. */
    public static void quickFill(java.util.function.Predicate<ServerPlayer> when) { quickFill = quickFill.or(when); }

    public static float level(ServerPlayer player) {
        return LEVEL.getOrDefault(player.getUUID(), 0.0F);
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        boolean on = player.serverLevel().getGameRules().getBoolean(RULE);
        UUID id = player.getUUID();
        float level = LEVEL.getOrDefault(id, 0.0F);
        if (!on) {
            level = 0.0F;
        } else if (nearBoss(player)) {
            level = Math.min(1.0F, level + FILL * (quickFill.test(player) ? 2 : 1));
        } else {
            level = Math.max(0.0F, level - DRAIN);
        }
        LEVEL.put(id, level);
        Float sent = SENT.get(id);
        boolean full = level >= 1.0F;
        if (sent == null || Math.abs(sent - level) >= 0.02F || (full && sent < 1.0F) || (!on && sent != -1.0F)) {
            SENT.put(id, on ? level : -1.0F);
            ToClient.send(player, new Sync(level, on));
        }
    }

    private static boolean nearBoss(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return false;
        return !player.serverLevel().getEntities((Entity) null, player.getBoundingBox().inflate(BOSS_RANGE),
                e -> e.isAlive() && e.getType().is(Tags.EntityTypes.BOSSES)).isEmpty();
    }

    static void dodge(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!player.serverLevel().getGameRules().getBoolean(RULE) || LEVEL.getOrDefault(id, 0.0F) < 1.0F) return;
        LEVEL.put(id, 0.0F);
        DODGING_UNTIL.put(id, player.serverLevel().getGameTime() + DODGE_TICKS);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(0, 0, 1);
        flat = flat.normalize().scale(1.6);
        player.setDeltaMovement(flat.x, 0.25, flat.z);
        player.hurtMarked = true;
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.2F);
        SENT.put(id, 0.0F);
        ToClient.send(player, new Sync(0.0F, true));
    }

    static void incoming(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Long until = DODGING_UNTIL.get(player.getUUID());
            if (until != null && player.serverLevel().getGameTime() < until) event.setCanceled(true);
        }
    }

    static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LEVEL.put(player.getUUID(), 0.0F);
            DODGING_UNTIL.remove(player.getUUID());
        }
    }

    /** What the client knows of its own meter. Read by the HUD layer. */
    public static final class ClientState {
        private static volatile Sync current = new Sync(0.0F, false);

        private ClientState() {}

        public static Sync get() { return current; }

        static void set(Sync sync) { current = sync; }
    }
}
