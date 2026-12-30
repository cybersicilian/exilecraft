package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TraitBalance;
import static com.cybersicilian.exile_core.character.CharacterVerbs.BREATH;
import static com.cybersicilian.exile_core.character.CharacterVerbs.COILS;
import static com.cybersicilian.exile_core.character.CharacterVerbs.DRINKS_MAGIC;
import static com.cybersicilian.exile_core.character.CharacterVerbs.HORNS;
import static com.cybersicilian.exile_core.character.CharacterVerbs.UNNOTICED;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.skills.Stance;
import com.cybersicilian.exile_core.skills.SkillEffects;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The species verbs of a fight: horns, coils, breath, drunk magic and how far off foes notice ({@link CharacterVerbs}). */
final class StrikeVerbs {
    static final String SHELL_GUARD = "shell_guard";
    static final float HORN_HARM = 3f;
    static final double HORN_PUSH = 0.8;
    static final int HORN_EVERY = 20 * 3, COIL_EVERY = 80, COIL_TICKS = 40, COIL_HOLD = 6, BREATH_EVERY = 20 * 30;
    /** Breath: a cone this long, this wide (the cosine at its edge), hurting and lighting what it reaches. */
    static final double BREATH_REACH = 6, BREATH_EDGE = 0.75;
    static final float BREATH_HARM = 4f, BREATH_BURN = 4f;
    /** Drunk magic: a twentieth of the bar for each heart of harm drunk. */
    static final double DRUNK_SHARE = 0.025;

    /** When each player's verb is ready again, in game time. */
    private static final Map<UUID, Map<String, Long>> READY = new HashMap<>();

    /** A breath or a blink asked for from the client, which alone knows of a use at nothing. */
    record Breathe() implements CustomPacketPayload {
        static final Type<Breathe> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "breathe"));
        static final StreamCodec<FriendlyByteBuf, Breathe> CODEC = StreamCodec.unit(new Breathe());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static StrikeVerbs instance;

    StrikeVerbs() { instance = this; }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToServer(Breathe.TYPE, Breathe.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) instance.gesture(p);
                })));
    }

    static boolean ready(Player p, String verb) {
        return READY.getOrDefault(p.getUUID(), Map.of()).getOrDefault(verb, Long.MIN_VALUE) <= p.level().getGameTime();
    }

    static void spend(Player p, String verb, int ticks) {
        READY.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).put(verb, p.level().getGameTime() + ticks);
    }

    static void extend(Player p, String verb, int ticks) {
        READY.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).merge(verb, p.level().getGameTime() + ticks, Long::max);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { READY.remove(e.getEntity().getUUID()); }

    /** A timed duck catches one projectile on the shell. Ordinary hits still use the passive damage scale. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void guard(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0 || !Characters.has(p, SHELL_GUARD)
                || !e.getSource().is(DamageTypeTags.IS_PROJECTILE) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !Stance.crouchedWithin(p, 10) || !ready(p, SHELL_GUARD)) return;
        spend(p, SHELL_GUARD, 20 * 6);
        e.setCanceled(true);
        Cue.burst(p.serverLevel(), p.position().add(0, 1, 0), SoundEvents.SHIELD_BLOCK, 0.8f, 0.7f, ParticleTypes.CRIT, 8);
    }

    static boolean magic(DamageSource src) {
        return src.is(SkillEffects.SPELLS) || src.is(Tags.DamageTypes.IS_MAGIC);
    }

    /** After armour and the levers have had their say: half of what magic would do is drunk instead. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onMagic(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Characters.has(p, DRINKS_MAGIC)) return;
        DamageSource src = e.getSource();
        if (!magic(src)) return;
        float drunk = e.getAmount() / 2;
        if (drunk <= 0) return;
        e.setAmount(e.getAmount() - drunk);
        ResonancePool.add(p, Math.max(1, (int) Math.round(drunk * ResonancePool.capacity(p) * DRUNK_SHARE)));
        Cue.motes(p.serverLevel(), p.position().add(0, 1.2, 0), ParticleTypes.END_ROD, 4, 0.3);
    }

    @SubscribeEvent
    public void onHit(LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        if (e.getNewDamage() <= 0 || src.is(DamageTypes.THORNS)) return;
        if (!(src.getDirectEntity() instanceof LivingEntity striker) || src.getEntity() != striker || striker == e.getEntity()) return;
        if (e.getEntity() instanceof ServerPlayer p && Characters.has(p, HORNS) && ready(p, HORNS)) {
            spend(p, HORNS, HORN_EVERY);
            butt(p, striker);
        }
        if (striker instanceof ServerPlayer p && swing(src) == p && Characters.has(p, COILS) && ready(p, COILS)
                && e.getEntity().isAlive() && !e.getEntity().getType().is(Tags.EntityTypes.BOSSES)) {
            spend(p, COILS, COIL_EVERY);
            e.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, COIL_TICKS, COIL_HOLD), p);
            p.level().playSound(null, e.getEntity().blockPosition(), SoundEvents.SNIFFER_STEP, SoundSource.PLAYERS, 0.8f, 0.7f);
        }
    }

    private static void butt(ServerPlayer p, LivingEntity striker) {
        Vec3 away = p.position().subtract(striker.position());
        striker.hurt(p.damageSources().thorns(p), HORN_HARM);
        striker.knockback(HORN_PUSH, away.x, away.z);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.PLAYERS, 0.9f, 0.9f);
    }

    @SubscribeEvent
    public void onSeen(LivingEvent.LivingVisibilityEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        e.modifyVisibility(TraitBalance.visibility(Characters.has(p, UNNOTICED), Characters.has(p, FlawVerbs.HEAVY_FOOTED),
                Characters.has(p, BoonVerbs.STOCK_STILL) && concealed(p)));
        if (!ready(p, "flaw_beacon")) e.modifyVisibility(2.0);
        if (PeopleVerbs.lit(p)) e.modifyVisibility(PeopleVerbs.LIT_SEEN);
    }

    static void reveal(Player p) {
        spend(p, "revealed", 20 * 6);
    }

    static boolean concealed(Player p) {
        return CharacterVerbs.still(p) && ready(p, "revealed");
    }

    /** Player credit and vanilla damage tags without treating a gore, execution or landing as a swing. */
    static final class Technique extends DamageSource {
        Technique(ServerPlayer p) { super(p.damageSources().playerAttack(p).typeHolder(), p); }
    }

    static ServerPlayer swing(DamageSource src) {
        return !(src instanceof Technique) && src.is(DamageTypes.PLAYER_ATTACK)
                && src.getDirectEntity() instanceof ServerPlayer p && src.getEntity() == p ? p : null;
    }

    // ---- breath ----------------------------------------------------------------------------------------------------

    private static boolean poised(Player p, InteractionHand hand, String verb) {
        return hand == InteractionHand.MAIN_HAND && p.isSecondaryUseActive() && p.getMainHandItem().isEmpty()
                && Characters.has(p, verb);
    }

    /** Sneak and an empty hand used at nothing: a breath, or a blink. */
    private void gesture(ServerPlayer p) {
        com.cybersicilian.exile_core.skills.StormPerks.clap(p, InteractionHand.MAIN_HAND);   // Thunderclap: checks its own storm and perk
        com.cybersicilian.exile_core.skills.QuirkPerks.spit(p);   // Spit It Out: checks its own poison and perk
        com.cybersicilian.exile_core.skills.SeedSpitting.spit(p);   // a seed spat: checks its own seeds and level
        com.cybersicilian.exile_core.skills.LichSouls.storm(p);   // Soul Storm: checks its own form, souls and perk
        com.cybersicilian.exile_core.skills.VampirePerks.gesture(p);   // Crimson Lash, Blood Ward: check their own form and perks
        com.cybersicilian.exile_core.skills.WardBonds.tourniquet(p);   // Tourniquet: checks its own bleeding and perk
        com.cybersicilian.exile_core.skills.HandyPerks.blow(p);   // Blow It Back: checks its own cloud and perk
        com.cybersicilian.exile_core.skills.RoughLivingPerks.pulse(p);   // Take Your Pulse: checks its own perk
        com.cybersicilian.exile_core.implant.CyberneticsPerks.remote(p);   // Interface: checks its own implant and perk
        if (poised(p, InteractionHand.MAIN_HAND, BREATH)) breathe(p);
        else if (p.isAlive() && !p.isSpectator() && poised(p, InteractionHand.MAIN_HAND, PeopleVerbs.BLINK)) PeopleVerbs.blink(p);
    }

    /** Client: sneak and use an empty hand at nothing. */
    @SubscribeEvent
    public void onUseNothing(PlayerInteractEvent.RightClickEmpty e) {
        // Thunderclap, Spit It Out, Soul Storm, Crimson Lash, Blood Ward: the server knows the perks, so every bare crouch-use goes
        boolean bare = e.getHand() == InteractionHand.MAIN_HAND && e.getEntity().isSecondaryUseActive() && e.getEntity().getMainHandItem().isEmpty();
        if (bare || poised(e.getEntity(), e.getHand(), BREATH) || poised(e.getEntity(), e.getHand(), PeopleVerbs.BLINK)) PacketDistributor.sendToServer(new Breathe());
    }

    /** Sneak and use an empty hand on a creature breathes at it instead of handling it. */
    @SubscribeEvent
    public void onUseCreature(PlayerInteractEvent.EntityInteract e) {
        if (!poised(e.getEntity(), e.getHand(), BREATH)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getEntity() instanceof ServerPlayer p) breathe(p);
    }

    private void breathe(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || !poised(p, InteractionHand.MAIN_HAND, BREATH)) return;
        if (!ready(p, BREATH) || p.isUnderWater()) {
            Cue.no(p, p.isUnderWater() ? Why.WET : Why.TIME);
            Cue.motes(p.serverLevel(), p.getEyePosition(), ParticleTypes.SMOKE, 3, 0.1);
            return;
        }
        spend(p, BREATH, BREATH_EVERY);
        ServerLevel level = p.serverLevel();
        Vec3 from = p.getEyePosition(), look = p.getLookAngle();
        level.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.7f);
        for (int i = 1; i <= BREATH_REACH * 2; i++) {
            Vec3 at = from.add(look.scale(i * 0.5));
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y - 0.2, at.z, 4 + i, i * 0.06, i * 0.06, i * 0.06, 0.02);
        }
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BREATH_REACH), l -> l != p && l.isAlive())) {
            Vec3 to = l.getBoundingBox().getCenter().subtract(from);
            if (to.length() > BREATH_REACH + l.getBbWidth() / 2 || to.normalize().dot(look) < BREATH_EDGE) continue;
            if (l.isAlliedTo(p) || !p.hasLineOfSight(l)) continue;
            if (l.hurt(p.damageSources().source(DamageTypes.FIREBALL, p, p), BREATH_HARM)) l.igniteForSeconds(BREATH_BURN);
        }
    }
}
