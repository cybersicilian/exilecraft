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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Adrenaline (Exile Core, #184): the harder Resonance modes' player meter. While the {@link #RULE} game rule is on
 * (Exile Frontier turns it on in Dissonant and Hollow worlds), the meter fills while you stay within reach of a
 * boss ({@code #c:bosses}) and drains when you leave or die. Full, it makes your next dodge roll a burst: further,
 * and through any hit for one second (Ian, 2026-12-01: one dodge; Exile Compat calls {@link #spendBurst} from the
 * roll, #1474). It is a verb, not a damage bonus.
 */
public final class Adrenaline {
    /** The game rule that turns Adrenaline on. */
    public static final GameRules.Key<GameRules.BooleanValue> RULE = GameRules.register("exileAdrenaline",
            GameRules.Category.PLAYER, GameRules.BooleanValue.create(false));
    static final double BOSS_RANGE = 40.0;
    /** Fills in about 30 seconds near a boss, drains in about 60 away from one; checked every 10 ticks. */
    static final float FILL = 1.0F / 60.0F;
    static final float DRAIN = 1.0F / 120.0F;
    /** How long a burst roll is invulnerable, in ticks. */
    public static final int BURST_TICKS = 20;

    private static final Map<UUID, Float> LEVEL = new HashMap<>();
    private static final Map<UUID, Float> SENT = new HashMap<>();
    /** The game tick each player's last burst roll ends at. */
    private static final Map<UUID, Long> BURST_UNTIL = new HashMap<>();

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

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientState.set(msg))));
        NeoForge.EVENT_BUS.addListener(Adrenaline::tick);
        NeoForge.EVENT_BUS.addListener(Adrenaline::died);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            LEVEL.remove(id);
            SENT.remove(id);
            BURST_UNTIL.remove(id);
        });
    }

    private static java.util.function.Predicate<ServerPlayer> quickFill = p -> false;

    /** Who builds adrenaline twice as fast (the adrenal flask, #718); each source adds its own. */
    public static void quickFill(java.util.function.Predicate<ServerPlayer> when) { quickFill = quickFill.or(when); }

    public static float level(ServerPlayer player) {
        return LEVEL.getOrDefault(player.getUUID(), 0.0F);
    }

    /** A rally adds a fraction of the real meter, subject to the same rule and ceiling as proximity. */
    public static void rally(ServerPlayer player, float amount) {
        if (!player.serverLevel().getGameRules().getBoolean(RULE) || !Float.isFinite(amount) || amount <= 0) return;
        float value = Math.min(1, level(player) + amount);
        LEVEL.put(player.getUUID(), value);
        SENT.put(player.getUUID(), value);
        ToClient.send(player, new Sync(value, true));
    }

    /** Fills the meter at once, for GameTests of the burst roll (Exile Compat's OneDodgeGameTest); play never calls it. */
    public static void fill(ServerPlayer player) {
        LEVEL.put(player.getUUID(), 1.0F);
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        boolean on = player.serverLevel().getGameRules().getBoolean(RULE);
        UUID id = player.getUUID();
        float level = LEVEL.getOrDefault(id, 0.0F);
        if (!on) {
            level = 0.0F;
        } else if (nearBoss(player)) {
            float rate = (float) (1.0 + Math.max(0.0,
                    com.cybersicilian.exile_core.skills.SkillStats.hook(player, com.cybersicilian.exile_core.skills.SkillStats.ADRENALINE_RATE)));
            level = Math.min(1.0F, level + FILL * rate * (quickFill.test(player) ? 2 : 1));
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

    /**
     * Spends a full meter on a burst, if the rule is on and the meter is full: plays the burst and empties the meter.
     * The caller (the dodge roll) makes the burst: {@link #BURST_TICKS} of invulnerability and a longer roll.
     */
    public static boolean spendBurst(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!player.serverLevel().getGameRules().getBoolean(RULE) || LEVEL.getOrDefault(id, 0.0F) < 1.0F) return false;
        LEVEL.put(id, 0.0F);
        BURST_UNTIL.put(id, player.serverLevel().getGameTime() + BURST_TICKS);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.2F);
        SENT.put(id, 0.0F);
        ToClient.send(player, new Sync(0.0F, true));
        return true;
    }

    /**
     * Whether {@code entity} is a player inside a burst roll now ({@link #BURST_TICKS} from {@link #spendBurst}), server
     * side. A fight whose attack is a thing in the world (a beam, a lane) asks this so the burst passes through it,
     * not only its damage (the Prism Choir's beams, #3454).
     */
    public static boolean bursting(Entity entity) {
        Long until = BURST_UNTIL.get(entity.getUUID());
        return until != null && until > entity.level().getGameTime();
    }

    static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LEVEL.put(player.getUUID(), 0.0F);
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
