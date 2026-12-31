package com.cybersicilian.exile_core.stamina;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.HitLocator;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.FlawVerbs;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-owned work budget. Movement integrations spend through the same API as vanilla actions. */
public final class Stamina {
    public static final float BASE = 100.0F;
    public static final float SPRINT_PER_SECOND = 8.0F;
    public static final float SWIM_PER_SECOND = 8.0F;
    public static final float JUMP_COST = 5.0F;
    /** Jumping's Hop to It: a jump costs no stamina. */
    public static final String HOP_TO_IT = "jumping.hop_to_it";
    /** A swing at the reference speed (a sword's 1.6 attacks a second); other weapons scale from it (#2966). */
    public static final float MELEE_COST = 4.0F;
    /** A dodge roll (Monster Expansion's, the pack's one dodge; #325, #1474). */
    public static final float ROLL_COST = 15.0F;
    static final double MELEE_REFERENCE_SPEED = 1.6;
    /** A swing never costs less than half the reference nor more than three times it (fists, sledges). */
    static final float MELEE_MIN_FACTOR = 0.5F, MELEE_MAX_FACTOR = 3.0F;
    public static final float REGEN_PER_SECOND = 20.0F;
    public static final int REGEN_DELAY_TICKS = 20;
    public static final float LOW_CALORIES = 0.10F;
    public static final float LOW_CALORIE_REGEN_FACTOR = 0.5F;
    private static final float TICKS_PER_SECOND = 20.0F;
    /** The feat that sprints past empty (feats.json) and what each second of it costs a leg, in health. */
    public static final String OVERREACH = "overreach";
    public static final float OVERREACH_STRAIN_PER_SECOND = 0.5F;
    /**
     * Agility's Pace Setter (Runner, 30; #98): a plain sprint, the steady jog, spends nothing. ParCool's fast run and
     * every other move still spend through {@link #spend}.
     */
    public static final String PACE_SETTER = "agility.pace_setter";
    /** Agility's Ledge Hang (Climber, 40): holding on to a ledge (ParCool's hang_on) spends nothing ({@code ParCoolStamina}). */
    public static final String LEDGE_HANG = "agility.ledge_hang";
    /** Self Awareness: Last Reserves (once a day a dry bar gets a quarter back), Steady Breathing (regen half a second sooner). */
    public static final String LAST_RESERVES = "self_awareness.last_reserves", STEADY_BREATHING = "self_awareness.steady_breathing";
    static final float RESERVE_SHARE = 0.25F;
    static final int STEADY_SOONER = 10;
    private static final String RESERVES_DAY = "exile_last_reserves";
    private static final float SYNC_STEP = 1.0F;

    public static final GameRules.Key<GameRules.BooleanValue> RULE = GameRules.register("exileStamina",
            GameRules.Category.PLAYER, GameRules.BooleanValue.create(true));

    private static final Map<UUID, Meter> METERS = new HashMap<>();
    private static final Map<UUID, Sync> SENT = new HashMap<>();

    private Stamina() {}

    private static final class Meter {
        float value;
        long lastSpend;
        long lastMelee = Long.MIN_VALUE;

        Meter(float max, long now) {
            value = max;
            lastSpend = now - REGEN_DELAY_TICKS;
        }
    }

    /** Absolute value and effective maximum; a failed spend is an event, not a lasting meter state. */
    public record Sync(float value, float max, boolean enabled, boolean shudder, boolean overreach)
            implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(id("stamina"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeFloat(s.value); buf.writeFloat(s.max);
                    buf.writeBoolean(s.enabled); buf.writeBoolean(s.shudder); buf.writeBoolean(s.overreach);
                }, buf -> new Sync(buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Empty-space melee swings have no vanilla server attack event. The server chooses the cost. */
    public record Miss() implements CustomPacketPayload {
        public static final Type<Miss> TYPE = new Type<>(id("stamina_miss"));
        public static final StreamCodec<FriendlyByteBuf, Miss> CODEC = StreamCodec.unit(new Miss());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientState.set(msg)))
                .playToServer(Miss.TYPE, Miss.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) melee(player);
                })));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(Stamina::tick);
        game.addListener((LivingEvent.LivingJumpEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player && !ExileSkills.has(player, HOP_TO_IT)) spend(player, JUMP_COST);   // Jumping's Hop to It (#2421)
        });
        game.addListener((AttackEntityEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) melee(player);
        });
        game.addListener((PlayerEvent.PlayerLoggedInEvent e) -> reset(e.getEntity()));
        game.addListener((PlayerEvent.PlayerRespawnEvent e) -> reset(e.getEntity()));
        game.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) sync(player, false, true);
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            METERS.remove(id);
            SENT.remove(id);
        });
        game.addListener((ServerStoppedEvent e) -> { METERS.clear(); SENT.clear(); });
    }

    private static boolean exempt(Player player) {
        return player.isCreative() || player.isSpectator() || player instanceof FakePlayer;
    }

    private static boolean enabled(ServerPlayer player) {
        return !exempt(player) && player.serverLevel().getGameRules().getBoolean(RULE);
    }

    /** Effective maximum: base plus Stamina Vessels and gear ({@code Vitals}), then the body's injury/sickness multiplier. */
    public static float max(Player player) {
        if (player.level().isClientSide) return ClientState.get().max();
        float base = BASE + com.cybersicilian.exile_core.vitals.Vitals.staminaBonus(player);
        return Math.max(0.0F, base * (float) ExileBody.penalties(player).stamina());
    }

    /** On the client this is the local player's most recent server reading. */
    public static float get(Player player) {
        if (player.level().isClientSide) return ClientState.get().value();
        if (!(player instanceof ServerPlayer sp) || !enabled(sp)) return max(player);
        return Math.min(max(player), meter(sp).value);
    }

    public static float fraction(Player player) {
        float max = max(player);
        return max <= 0.0F ? 0.0F : Math.clamp(get(player) / max, 0.0F, 1.0F);
    }

    /**
     * Spend a base cost (Agility is applied here, including for future parkour/vehicle consumers).
     * Insufficient attempts drain the remainder, return false and shudder; actions may still proceed at zero.
     * Disabled/exempt meters always succeed. Invalid amounts are rejected without changing the meter.
     */
    public static boolean spend(ServerPlayer player, float amount) {
        return spend(player,amount,true);
    }

    /** For transactional work. A declined operation consumes neither effort nor material. */
    public static boolean trySpend(ServerPlayer player,float amount) {
        return spend(player,amount,false);
    }

    private static boolean spend(ServerPlayer player,float amount,boolean exhaustOnFailure) {
        if (!Float.isFinite(amount) || amount < 0.0F) return false;
        if (amount == 0.0F || !enabled(player)) return true;
        for (var source : FREE_COSTS) if (source.test(player)) return true;
        float cost = amount * costFactor(player);
        if (cost <= 0.0F) return true;
        Meter meter = meter(player);
        float value = get(player);
        boolean enough = value >= cost;
        if (!enough && !exhaustOnFailure) return false;
        meter.value = Math.max(0.0F, value - cost);
        meter.lastSpend = now(player);
        if (value > 0.0F && meter.value == 0.0F && !(player instanceof FakePlayer)) {
            com.cybersicilian.exile_core.data.ActXpTable.award(player, com.cybersicilian.exile_core.skills.Senses.WINDED, null, 0);   // Self Awareness
            if (ExileSkills.has(player, LAST_RESERVES) && lastReservesToday(player)) meter.value = max(player) * RESERVE_SHARE;
        }
        if (meter.value == 0.0F && !overreaches(player)) player.setSprinting(false);
        sync(player, !enough, false);
        return enough;
    }

    /** Whether today's Last Reserves is still to come; marks it taken. */
    private static boolean lastReservesToday(ServerPlayer player) {
        long day = player.level().getDayTime() / 24000L;
        var data = player.getPersistentData();
        if (data.contains(RESERVES_DAY) && data.getLong(RESERVES_DAY) == day) return false;
        data.putLong(RESERVES_DAY, day);
        return true;
    }

    /** The Overreach feat: sprint on past an empty bar. */
    public static boolean overreaches(ServerPlayer player) { return ExileSkills.hasFeat(player, OVERREACH); }

    /** Overreach's price: each second sprinting on empty strains a leg (vanilla damage without First Aid). */
    private static void strain(ServerPlayer player) {
        BodyPart leg = player.getRandom().nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        ExileBody.hurt(player, leg, OVERREACH_STRAIN_PER_SECOND, HitLocator.Kind.UNLOCATED);
    }

    private static float costFactor(ServerPlayer player) {
        return (float) Math.clamp(1.0 - ExileSkills.bonus(player, "agility.stamina_cost"), 0.0, 1.0)
                * com.cybersicilian.exile_core.skills.passive.PassiveWork.staminaCost(player);   // stamina passives (Fasting, Coaching…)
    }

    /** Used at the sprint transition as well as each tick; remote client players are not our meter. */
    public static boolean canSprint(Player player) {
        if (exempt(player)) return true;
        if (player.level().isClientSide) {
            return !player.isLocalPlayer() || !ClientState.get().enabled() || get(player) > 0.0F
                    || ClientState.get().overreach();
        }
        return !(player instanceof ServerPlayer sp) || !enabled(sp) || get(player) > 0.0F || overreaches(sp);
    }

    private static Meter meter(ServerPlayer player) {
        return METERS.computeIfAbsent(player.getUUID(), id -> new Meter(max(player), now(player)));
    }

    private static long now(ServerPlayer player) {
        // One clock across dimension changes, even if a dimension has a custom time.
        return player.server.overworld().getGameTime();
    }

    /**
     * One charge per swing. Better Combat (2.4.0) keeps to this with no code of its own: a swing that hits sends one
     * attack request, served in one tick as {@code player.attack} per target (each an {@link AttackEntityEvent}, folded
     * into one charge here); a swing that hits nothing posts NeoForge's LeftClickEmpty on the client, which sends
     * {@link Miss}. Its vanilla click is cancelled, so a swing never reaches both paths.
     */
    private static void melee(ServerPlayer player) {
        if (!enabled(player) || !player.isAlive()) return;
        Meter meter = meter(player);
        long now = now(player);
        if (meter.lastMelee == now) return; // one action if an integration also reports the same swing
        meter.lastMelee = now;
        for (Predicate<ServerPlayer> free : FREE_SWINGS) if (free.test(player)) return;
        spend(player, swingCost(player.getAttributeValue(Attributes.ATTACK_SPEED)));
    }

    /**
     * What one swing costs at an attack speed: inversely to the speed, so a slow sledge swing is dear and a quick
     * dagger jab cheap (#2966). A dagger at 2.0 pays 3.2, a sword 4, an axe at 0.8 pays 8, anything at 0.53 or
     * slower 12. Speed is the held weapon's live attribute, so Wielding's grip and stance changes count too.
     */
    static float swingCost(double attackSpeed) {
        if (!Double.isFinite(attackSpeed) || attackSpeed <= 0) return MELEE_COST * MELEE_MAX_FACTOR;
        return MELEE_COST * (float) Math.clamp(MELEE_REFERENCE_SPEED / attackSpeed, MELEE_MIN_FACTOR, MELEE_MAX_FACTOR);
    }

    /** Gives back some stamina, never past the maximum (a lick of salt, Licking). */
    public static void restore(ServerPlayer player, float amount) {
        if (!enabled(player) || amount <= 0) return;
        meter(player).value = Math.min(max(player), meter(player).value + amount);
        sync(player, false, false);
    }

    /** Fills the meter to its maximum (the second-wind flask's kill, #718). */
    public static void refill(ServerPlayer player) {
        if (!enabled(player)) return;
        meter(player).value = max(player);
        sync(player, false, false);
    }

    private static final List<Predicate<ServerPlayer>> FREE_COSTS = new CopyOnWriteArrayList<>();

    /** Covers all exertion, including shared wheel requests. */
    public static void freeCosts(Predicate<ServerPlayer> when) { FREE_COSTS.add(when); }

    private static final List<Predicate<ServerPlayer>> FREE_SWINGS = new CopyOnWriteArrayList<>();

    /** A source of swings that cost nothing (the fury flask, #97); each is asked on every melee swing. */
    public static void freeSwings(Predicate<ServerPlayer> when) { FREE_SWINGS.add(when); }

    private static final List<Predicate<ServerPlayer>> FREE_SPRINTS = new CopyOnWriteArrayList<>();

    /** A source of sprinting that costs nothing (Sprinting's Warm Up, #3461); each is asked on every sprinting tick. */
    public static void freeSprints(Predicate<ServerPlayer> when) { FREE_SPRINTS.add(when); }

    private static void reset(Player player) {
        if (!(player instanceof ServerPlayer sp) || player instanceof FakePlayer) return;
        METERS.remove(player.getUUID());
        sync(sp, false, true);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        Meter meter = meter(player);
        float max = max(player);
        meter.value = Math.min(meter.value, max);
        if (!enabled(player)) {
            meter.value = max;
            meter.lastSpend = now(player) - REGEN_DELAY_TICKS;
        } else if (player.isAlive()) {
            if (!canSprint(player)) player.setSprinting(false);
            if (!player.isPassenger() && (player.isSprinting() || player.isSwimming())
                    && !com.cybersicilian.exile_core.skills.WaterPerks.treading(player)
                    && !com.cybersicilian.exile_core.skills.GlidePerks.drafting(player)) {
                if (meter.value == 0.0F && player.isSprinting() && overreaches(player)) {
                    meter.lastSpend = now(player); // overreaching: no regen, and a leg pays instead of the bar
                    if (player.tickCount % 20 == 0) strain(player);
                } else if ((player.isSwimming() || !ExileSkills.has(player, PACE_SETTER))
                        && (player.isSwimming() || !com.cybersicilian.exile_core.skills.HornPerks.freeSprint(player))   // Charge Call
                        && (player.isSwimming() || FREE_SPRINTS.stream().noneMatch(f -> f.test(player)))) {
                    spend(player, (player.isSwimming() ? SWIM_PER_SECOND
                            : SPRINT_PER_SECOND * (float) (1 - ExileSkills.bonus(player, "sprinting.stamina_spent_sprinting"))) / TICKS_PER_SECOND);
                }
            } else if (now(player) - meter.lastSpend >= REGEN_DELAY_TICKS * (Characters.has(player, FlawVerbs.SHORT_BREATH) ? 2 : 1)
                            - (ExileSkills.has(player, STEADY_BREATHING) ? STEADY_SOONER : 0)) {
                float food = ExileXp.of(player).calories().fraction() < LOW_CALORIES ? LOW_CALORIE_REGEN_FACTOR : 1.0F;
                food *= com.cybersicilian.exile_core.skills.passive.PassiveWork.staminaRegen(player);   // Bushcraft, Hitchhiking
                float paced = 1.0F + (float) ExileSkills.bonus(player, "self_awareness.stamina_regained");   // Self Awareness: up to +25%
                meter.value = Math.min(max, meter.value + REGEN_PER_SECOND / TICKS_PER_SECOND * food * paced * FlawVerbs.recovery(player));
            }
        }
        sync(player, false, false);
    }

    private static void sync(ServerPlayer player, boolean shudder, boolean force) {
        if (player instanceof FakePlayer) return;
        Sync next = new Sync(get(player), max(player), enabled(player), shudder, overreaches(player));
        Sync previous = SENT.get(player.getUUID());
        boolean endpoint = previous != null && next.value() != previous.value()
                && (next.value() == 0.0F || next.value() == next.max());
        boolean low = previous != null && (next.value() < next.max() * 0.2F) != (previous.value() < previous.max() * 0.2F);
        if (force || shudder || previous == null || next.enabled() != previous.enabled() || next.max() != previous.max()
                || next.overreach() != previous.overreach()
                || Math.abs(next.value() - previous.value()) >= SYNC_STEP || endpoint || low) {
            SENT.put(player.getUUID(), next);
            ToClient.send(player, next);
        }
    }

    /** Client-only data without references to client classes, so payload registration is dedicated-server safe. */
    public static final class ClientState {
        public static final long SHUDDER_MS = 300;
        private static volatile Sync current = new Sync(BASE, BASE, false, false, false);
        private static volatile long shudderUntil;

        private ClientState() {}

        public static Sync get() { return current; }

        public static boolean shuddering(long nowMs) { return nowMs < shudderUntil; }

        static void set(Sync sync) {
            current = sync;
            if (sync.shudder()) shudderUntil = System.currentTimeMillis() + SHUDDER_MS;
        }

        public static void clear() {
            current = new Sync(BASE, BASE, false, false, false);
            shudderUntil = 0;
        }
    }
}
