package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Bravery (docs/progression/skills-niche-8.md): trained by hitting what should scare you, it steadies the view in a
 * fight. The server tells the client its level and how much of the shake it takes off at login, on waking or
 * respawning and at a level-up, so nothing is added to a tick; the client's mixins read {@link ClientState}:
 * {@code mixin/compat/firstaid/client} (First Aid's adrenaline display), {@code mixin/compat/perception/client}
 * (Perception's shake) and {@code mixin/compat/monsterexpansion/client} (the great beasts' roars).
 */
public final class Bravery {
    public static final String SKILL = "bravery", CALM = "bravery.shake_pale_edge";
    public static final ResourceLocation ACT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "brave_hit");
    public static final int UNFLINCHING = 20, CLEAR_EARS = 45, CLEAR_EYES = 70, FEARLESS = 99;
    static final String FIRST_IN = "bravery.first_in", STEP_IN = "bravery.step_in", OUTNUMBERED = "bravery.outnumbered",
            LEAD = "bravery.lead_by_example", DONT_LOOK_AWAY = "bravery.don_t_look_away";
    static final float DAUNTING = 2, HALF = 0.5F;
    static final int CROWD = 3, STAGGER_TICKS = 30, LEND_TICKS = 200, CROWD_LOOK_GAP = 20;
    static final double CROWD_RANGE = 12, STEP_RANGE = 6, LEAD_RANGE = 8;
    private static final List<Holder<MobEffect>> HOLDS = List.of(MobEffects.WEAKNESS, MobEffects.MOVEMENT_SLOWDOWN);

    /** Server to client: the Bravery level and the share of the shake it takes off; {@code lent} ticks for an ally's. */
    public record Sync(int level, float calm, int lent) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bravery"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> { buf.writeVarInt(s.level); buf.writeFloat(s.calm); buf.writeVarInt(s.lent); },
                buf -> new Sync(buf.readVarInt(), buf.readFloat(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final Map<LivingEntity, Long> wounds = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> inspired = new WeakHashMap<>();

    private Bravery() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientState.set(msg))));
        NeoForge.EVENT_BUS.register(new Bravery());
    }

    private static Skill skill() { return Skill.require(SKILL); }

    /** The share of the shake, blur and muffle this player's Bravery takes off, 0 to 1. */
    public static float calm(ServerPlayer p) {
        return ExileSkills.level(p, skill()) >= FEARLESS ? 1 : (float) ExileSkills.bonus(p, CALM);
    }

    static Sync state(ServerPlayer p, int lent) { return new Sync(ExileSkills.level(p, skill()), calm(p), lent); }

    private static void sync(Player player) {
        if (player instanceof ServerPlayer p) ToClient.send(p, state(p, 0));
    }

    /** Called by {@link com.cybersicilian.exile_core.data.ExileXp} for every gain. */
    public static void gained(ServerPlayer p, Progress.Gain gain) {
        if (gain.leveled() && gain.skill().id().equals(SKILL)) sync(p);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) { sync(e.getEntity()); }

    /** Also a handing over between sleepers, which respawns the body (character.SleeperSwap). */
    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) { sync(e.getEntity()); }

    // ---- what should scare you ------------------------------------------------------------------------------------

    /** A boss, or a hostile with at least twice the player's health. */
    static boolean daunting(LivingEntity foe, Player p) {
        return foe.getType().is(Tags.EntityTypes.BOSSES)
                || foe instanceof Enemy && foe.getMaxHealth() >= p.getMaxHealth() * DAUNTING;
    }

    /** Whether three or more hostiles near the player are hunting them. */
    static boolean outnumbered(Player p) {
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(CROWD_RANGE),
                m -> m instanceof Enemy && m.isAlive() && m.getTarget() == p).size() >= CROWD;
    }

    /** A blow landed on a daunting foe, or on any while outnumbered, trains Bravery; First In and Lead by Example act. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHit(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0 || !NicheActs.real(e.getSource().getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getSource().getEntity();
        LivingEntity foe = e.getEntity();
        boolean daunting = daunting(foe, p);
        if (daunting || foe instanceof Enemy && NicheActs.rationed(p, "brave_look", CROWD_LOOK_GAP) && outnumbered(p)) {
            NicheActs.credit(p, ACT, BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType()), 0);
        }
        if (!daunting) return;
        if (ExileSkills.has(p, FIRST_IN) && foe.getHealth() + e.getNewDamage() >= foe.getMaxHealth()) firstIn(p, foe);
        if (foe.getMaxHealth() < p.getMaxHealth() * DAUNTING) return;
        if (ExileSkills.has(p, DONT_LOOK_AWAY)) wounds.put(foe, foe.level().getGameTime() + 100);
        if (ExileSkills.has(p, LEAD)) lead(p);
    }

    /** First In: the opening blow draws the foe and staggers it. */
    private static void firstIn(ServerPlayer p, LivingEntity foe) {
        if (foe instanceof Mob mob) mob.setTarget(p);
        CombatBalance.stagger(foe, STAGGER_TICKS, 2, 1);
    }

    private static boolean fear(Holder<MobEffect> effect) {
        return effect.unwrapKey().map(k -> k.location().getPath().endsWith("fear")).orElse(false);
    }

    private static boolean active(Map<? extends LivingEntity, Long> timers, LivingEntity who) {
        Long until = timers.get(who);
        if (until == null) return false;
        if (who.level().getGameTime() < until) return true;
        timers.remove(who);
        return false;
    }

    private static void lead(ServerPlayer p) {
        long end = p.level().getGameTime() + LEND_TICKS;
        for (ServerPlayer ally : p.serverLevel().players()) {
            if (ally == p || !ally.isAlive() || ally.distanceTo(p) > LEAD_RANGE
                    || !SentinelPerks.ally(p, ally) && !p.isAlliedTo(ally)) continue;
            if (Long.valueOf(end).equals(inspired.put(ally, end))) continue;
            for (var effect : List.copyOf(ally.getActiveEffects()))
                if (fear(effect.getEffect())) ally.removeEffect(effect.getEffect());
            ToClient.send(ally, new Sync(FEARLESS, 1, LEND_TICKS));
        }
    }

    /** Step In: a hostile that turns on an ally under half health turns on this player instead. */
    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getEntity() instanceof Mob mob) || !(mob instanceof Enemy)) return;
        LivingEntity hurt = e.getNewAboutToBeSetTarget();
        if (hurt == null || hurt.level().isClientSide || hurt.getHealth() >= hurt.getMaxHealth() * HALF) return;
        for (Player other : hurt.level().players()) {
            if (other == hurt || !NicheActs.real(other) || !other.isAlive() || other.distanceTo(hurt) > STEP_RANGE) continue;
            if (!(other instanceof ServerPlayer guard) || !mob.canAttack(guard) || !ExileSkills.has(guard, STEP_IN)
                    || !SentinelPerks.ally(guard, hurt) && !guard.isAlliedTo(hurt)) continue;
            e.setNewAboutToBeSetTarget(other);
            return;
        }
    }

    /** Outnumbered: with three or more hostiles on you, Weakness and Slowness can't take hold. */
    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer ally && active(inspired, ally)
                && e.getEffectInstance() != null && fear(e.getEffectInstance().getEffect())) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            return;
        }
        if (e.getEffectInstance() == null || !HOLDS.contains(e.getEffectInstance().getEffect())) return;
        if (e.getEntity() instanceof ServerPlayer p && NicheActs.real(p) && ExileSkills.has(p, OUTNUMBERED) && outnumbered(p)) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Another attacker taking kill credit cannot shorten a fresh wound. */
    @SubscribeEvent
    public void onHeal(LivingHealEvent e) {
        if (!e.getEntity().level().isClientSide && active(wounds, e.getEntity())) e.setCanceled(true);
    }

    /** What the client knows of its own nerve, read by the view mixins each frame. No client classes. */
    @net.neoforged.fml.common.EventBusSubscriber(modid=ExileCore.MODID, value=net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class ClientState {
        /** Perception ships its shake at full strength with no setting for it; the pack halves it (Ian, 2 Dec 2026). */
        public static final float PERCEPTION = 0.5F;
        private static volatile Sync own = new Sync(1, 0, 0), lent = own;
        private static volatile long lentUntil;

        @SubscribeEvent
        public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
            if (lentUntil > 0 && !net.minecraft.client.Minecraft.getInstance().isPaused()) lentUntil--;
        }

        @SubscribeEvent
        public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            lentUntil = 0;
            own = new Sync(1, 0, 0);
        }

        private ClientState() {}

        static void set(Sync s) {
            if (s.lent() == 0) {
                own = s;
                return;
            }
            lent = s;
            lentUntil = s.lent();
        }

        private static Sync now() {
            return lent.calm() > own.calm() && lentUntil > 0 ? lent : own;
        }

        /** How much of a shake, blur or muffle is left: 1 for none of the skill, 0 for Fearless. */
        public static float left() { return 1 - now().calm(); }

        public static boolean has(int unlock) { return now().level() >= unlock; }
    }
}
