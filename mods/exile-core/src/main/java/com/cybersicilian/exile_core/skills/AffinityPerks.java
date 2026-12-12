package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.resist.Resistances;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Harm-affinity perks (#1837, #1821):
 * <ul>
 *   <li><b>Grounding's Rubber Soles</b>: for two seconds after a shock lands, nothing can slow you.</li>
 *   <li><b>Grounding's Jump Start</b>: touch an FE machine bare-handed after a shock to surge 12,000 FE into it.</li>
 *   <li><b>Spellshock's Read It</b>: a spell that hits you is named over its caster.</li>
 *   <li><b>Spellshock's Hold the Thought</b>: an incoming spell hit does not knock you back or break an active cast.</li>
 *   <li><b>Spellshock's Return to Sender</b>: a spell projectile grazing past you turns back on its caster.</li>
 *   <li><b>Deep Breaths' Smoke Sight</b>: clears smoke blindness and grants brief night vision in smoky clouds.</li>
 *   <li><b>Deep Breaths' Fan It Out</b>: swinging blows lingering gas/smoke clouds downwind and shrinks them.</li>
 *   <li><b>Under Pressure's Equalise</b>: while you crouch, decompression / rising pressure harm does not land.</li>
 * </ul>
 */
public final class AffinityPerks {
    public static final String RUBBER_SOLES = "grounding.rubber_soles", JUMP_START = "grounding.jump_start",
            READ_IT = "spellshock.read_it", HOLD_THE_THOUGHT = "spellshock.hold_the_thought",
            RETURN_TO_SENDER = "spellshock.return_to_sender",
            SMOKE_SIGHT = "deep_breaths.smoke_sight", FAN_IT_OUT = "deep_breaths.fan_it_out",
            EQUALISE = "under_pressure.equalise";
    static final int SHOCK_TICKS = 40, JUMP_START_WINDOW = 200, JUMP_START_FE = 12_000, FAN_COOLDOWN = 20;
    static final double RISING = 0.05, GRAZE_RADIUS = 2.5;
    private static final String SHOCKED = "exile_shocked_at", ARCANE_AT = "exile_arcane_hit_at",
            FAN_AT = "exile_fan_at", RETURNED = "exile_returned";

    private AffinityPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AffinityPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onDamaged);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onEffect);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onKnockBack);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onTick);
    }

    /** Equalise cancels before resistances cut the hit; shock mark, arcane mark and Read It read the harm's kind. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Resist r = Resistances.against(e.getSource());
        if (r == Resist.PRESSURE && p.isCrouching() && (decompression(e.getSource()) || p.getDeltaMovement().y > RISING)
                && ExileSkills.has(p, EQUALISE)) {
            e.setCanceled(true);
            return;
        }
        if (r == Resist.LIGHTNING) p.getPersistentData().putLong(SHOCKED, p.level().getGameTime());
        if (r == Resist.ARCANE) {
            p.getPersistentData().putLong(ARCANE_AT, p.level().getGameTime());
            if (ExileSkills.has(p, READ_IT)) {
                Entity mark = e.getSource().getEntity() != null ? e.getSource().getEntity()
                        : e.getSource().getDirectEntity() != null ? e.getSource().getDirectEntity() : p;
                Cue.overheard(p, mark, spellName(e.getSource()));
            }
        }
    }

    /** Hold the Thought: a spell hit does not knock back or break an active item/spell channel. */
    private static void onKnockBack(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isUsingItem() || !NicheActs.real(p)) return;
        var d = p.getPersistentData();
        if (d.contains(ARCANE_AT) && p.level().getGameTime() - d.getLong(ARCANE_AT) <= 2 && ExileSkills.has(p, HOLD_THE_THOUGHT)) {
            e.setCanceled(true);
        }
    }

    /** Jump Start: touch a stopped FE machine bare-handed within 10 s of a shock to surge 12,000 FE into it. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, JUMP_START)) return;
        var d = p.getPersistentData();
        if (!d.contains(SHOCKED) || p.level().getGameTime() - d.getLong(SHOCKED) > JUMP_START_WINDOW) return;
        IEnergyStorage store = p.level().getCapability(Capabilities.EnergyStorage.BLOCK, e.getPos(), e.getFace());
        if (store == null) store = p.level().getCapability(Capabilities.EnergyStorage.BLOCK, e.getPos(), null);
        if (store == null || !store.canReceive()) return;
        int sent = store.receiveEnergy(JUMP_START_FE, false);
        if (sent <= 0) return;
        d.remove(SHOCKED);
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getPos().getX() + 0.5, e.getPos().getY() + 0.5,
                e.getPos().getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.1);
        p.level().playSound(null, e.getPos(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.35F, 1.8F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Return to Sender (grazing spell turnback), Smoke Sight (clear blindness in clouds), Fan It Out (swing blows clouds). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (p.tickCount % 2 == 0 && ExileSkills.has(p, RETURN_TO_SENDER)) returnGrazingSpells(p);
        if (p.tickCount % 20 == 0 && ExileSkills.has(p, SMOKE_SIGHT)) clearSmokeBlindness(p);
        if (p.swinging && p.swingTime == 1 && ExileSkills.has(p, FAN_IT_OUT)) fanClouds(p);
    }

    static int returnGrazingSpells(ServerPlayer p) {
        int turned = 0;
        for (Projectile proj : p.level().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(GRAZE_RADIUS))) {
            if (!proj.isAlive() || proj.getPersistentData().getBoolean(RETURNED)) continue;
            if (!(proj.getOwner() instanceof LivingEntity caster) || caster == p || !isSpellProjectile(proj)) continue;
            Vec3 toCaster = caster.getEyePosition().subtract(proj.position());
            if (toCaster.lengthSqr() < 1e-4) continue;
            double speed = Math.max(0.8, proj.getDeltaMovement().length());
            proj.setDeltaMovement(toCaster.normalize().scale(speed));
            proj.setOwner(p);
            proj.hurtMarked = true;
            proj.getPersistentData().putBoolean(RETURNED, true);
            p.serverLevel().sendParticles(ParticleTypes.ENCHANT, proj.getX(), proj.getY(), proj.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
            p.level().playSound(null, proj.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 1.5F);
            turned++;
        }
        return turned;
    }

    private static boolean isSpellProjectile(Projectile proj) {
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(proj.getType()).getPath();
        return path.contains("spell") || path.contains("bolt") || path.contains("missile") || path.contains("magic")
                || path.contains("orb") || path.contains("fireball") || path.contains("icicle") || path.contains("shard");
    }

    private static void clearSmokeBlindness(ServerPlayer p) {
        boolean inCloud = !p.level().getEntitiesOfClass(AreaEffectCloud.class, p.getBoundingBox().inflate(4.0)).isEmpty();
        if (p.hasEffect(MobEffects.BLINDNESS)) p.removeEffect(MobEffects.BLINDNESS);
        if (inCloud || p.hasEffect(MobEffects.DARKNESS)) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 60, 0, true, false, false));
        }
    }

    static int fanClouds(ServerPlayer p) {
        long now = p.level().getGameTime();
        var d = p.getPersistentData();
        if (d.contains(FAN_AT) && now - d.getLong(FAN_AT) < FAN_COOLDOWN) return 0;
        Vec3 look = p.getLookAngle();
        Vec3 ahead = p.getEyePosition().add(look.scale(2.5));
        var clouds = p.level().getEntitiesOfClass(AreaEffectCloud.class,
                p.getBoundingBox().move(look.scale(2.5)).inflate(3.5));
        if (clouds.isEmpty()) return 0;
        d.putLong(FAN_AT, now);
        int fanned = 0;
        for (AreaEffectCloud cloud : clouds) {
            float next = cloud.getRadius() * 0.5F;
            if (next < 0.4F) cloud.discard();
            else {
                cloud.setRadius(next);
                cloud.setPos(cloud.getX() + look.x * 4.0, cloud.getY(), cloud.getZ() + look.z * 4.0);
            }
            fanned++;
        }
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, ahead.x, ahead.y, ahead.z, 10, 0.6, 0.3, 0.6, 0.08);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.8F, 1.3F);
        return fanned;
    }

    /** Rubber Soles: a slow put on before or with the shock comes off once the shock has landed. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !shockedLately(p) || !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return;
        if (ExileSkills.has(p, RUBBER_SOLES)) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /** Rubber Soles: a slow that comes after the shock never takes hold. */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getEffectInstance().getEffect().value() != MobEffects.MOVEMENT_SLOWDOWN.value()) return;
        if (shockedLately(p) && ExileSkills.has(p, RUBBER_SOLES)) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    private static boolean shockedLately(ServerPlayer p) {
        var d = p.getPersistentData();
        return d.contains(SHOCKED) && p.level().getGameTime() - d.getLong(SHOCKED) <= SHOCK_TICKS;
    }

    private static boolean decompression(DamageSource source) {
        return source.typeHolder().unwrapKey().map(k -> k.location().getPath().contains("decompression")).orElse(false);
    }

    /** The spell is the thing that struck (a bolt, a missile); a spell cast straight on you is named by its school. */
    static Component spellName(DamageSource source) {
        Entity direct = source.getDirectEntity(), caster = source.getEntity();
        Component what = direct != null && direct != caster ? direct.getDisplayName()
                : Component.literal(source.typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse("a spell").replace('_', ' '));
        return caster != null
                ? Component.translatableWithFallback("exile_core.spellshock.read_it.by", "%s, cast by %s", what, caster.getDisplayName())
                : Component.translatableWithFallback("exile_core.spellshock.read_it", "%s", what);
    }
}
