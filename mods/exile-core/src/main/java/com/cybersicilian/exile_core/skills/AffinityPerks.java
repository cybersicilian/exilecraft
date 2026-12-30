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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Harm-affinity perks (#1837, #1821):
 * <ul>
 *   <li><b>Grounding's Rubber Soles</b>: for two seconds after a shock lands, nothing can slow you.</li>
 *   <li><b>Grounding's Jump Start</b>: spend a landed shock to feed an empty machine for a minute.</li>
 *   <li><b>Spellshock's Read It</b>: a spell that hits you is named over its caster.</li>
 *   <li><b>Spellshock's Hold the Thought</b>: an incoming spell hit does not knock you back or break an active cast.</li>
 *   <li><b>Spellshock's Return to Sender</b>: a spell projectile grazing past you turns back on its caster.</li>
 *   <li><b>Deep Breaths' Smoke Sight</b>: sees through real smoke cover, including an archer’s smoke arrows.</li>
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
    static final int SHOCK_TICKS = 40, FAN_COOLDOWN = 20;
    static final double RISING = 0.05, GRAZE_RADIUS = 2.5;
    private static final String SHOCKED = "exile_shocked_at", ARCANE_AT = "exile_arcane_hit_at",
            FAN_AT = "exile_fan_at", RETURNED = "exile_returned";

    private AffinityPerks() {}

    public static void init() {
        SpellContact.init();
        NeoForge.EVENT_BUS.addListener(AffinityPerks::flight);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AffinityPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onDamaged);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onEffect);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onKnockBack);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onTick);
    }

    /** Equalise cancels before resistances cut the hit; the arcane mark and Read It read the harm's kind. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Resist r = Resistances.against(e.getSource());
        if (r == Resist.PRESSURE && p.isCrouching() && (decompression(e.getSource()) || p.getDeltaMovement().y > RISING)
                && ExileSkills.has(p, EQUALISE)) {
            e.setCanceled(true);
            return;
        }
        if (SpellContact.spell(e.getSource())) {
            if (SpellContact.sheltered(p)) { e.setCanceled(true); return; }
            PerkAction.state(p).putLong(ARCANE_AT,p.level().getGameTime());
        }
    }

    /** Hold the Thought: a spell hit does not knock back or break an active item/spell channel. */
    private static void onKnockBack(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isUsingItem() || !NicheActs.real(p)) return;
        var d = PerkAction.state(p);
        if (d.contains(ARCANE_AT) && p.level().getGameTime() - d.getLong(ARCANE_AT) <= 2 && ExileSkills.has(p, HOLD_THE_THOUGHT)) {
            e.setCanceled(true);
        }
    }

    /** Fan It Out blows clouds on the first swing frame. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (p.swinging && p.swingTime == 1 && ExileSkills.has(p, FAN_IT_OUT)) fanClouds(p);
    }

    /** The closest approach must be on a completed flight segment, outside the collision box. */
    static boolean grazed(AABB target, Vec3 before, Vec3 after, Vec3 velocity) {
        Vec3 travel = after.subtract(before);
        double length2 = travel.lengthSqr();
        if (length2 < 1e-8 || travel.dot(velocity) <= 0) return false;
        Vec3 middle = target.getCenter();
        double t = middle.subtract(before).dot(travel) / length2;
        if (t < 0 || t >= 1 || velocity.dot(after.subtract(middle)) <= 0) return false;
        if (target.contains(before) || target.contains(after) || target.clip(before, after).isPresent()) return false;
        return target.distanceToSqr(before.add(travel.scale(t))) <= GRAZE_RADIUS * GRAZE_RADIUS;
    }

    /** Sample the completed segment, including a fast bolt which left the radius in one tick. */
    private static void flight(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Projectile proj) || !(proj.level() instanceof net.minecraft.server.level.ServerLevel level)
                || !proj.isAlive() || proj.tickCount<1) return;
        var school=SpellContact.school(proj);
        if (school==null && !(proj instanceof net.minecraft.world.entity.projectile.WitherSkull
                || proj instanceof net.minecraft.world.entity.projectile.DragonFireball
                || proj instanceof SpellContact.Guided)) return;
        if (proj.getPersistentData().getBoolean(RETURNED) || !(proj.getOwner() instanceof LivingEntity caster)
                || !caster.isAlive() || caster.level()!=level) return;
        double dy=proj.getBbHeight()*.5, dx=proj.getBbWidth()*.5;
        Vec3 before=proj.getPosition(0).add(0,dy,0), after=proj.position().add(0,dy,0);
        if (before.distanceToSqr(after)>64*64) return;
        var swept=new AABB(before,after).inflate(GRAZE_RADIUS+dx,GRAZE_RADIUS+dy,GRAZE_RADIUS+dx);
        for (var p:level.getEntitiesOfClass(ServerPlayer.class,swept)) {
            if (p==caster || !p.isAlive() || p.isSpectator() || !NicheActs.real(p)
                    || !ExileSkills.has(p,RETURN_TO_SENDER)) continue;
            if (!grazed(p.getBoundingBox().inflate(dx,dy,dx),before,after,proj.getDeltaMovement()) || !p.hasLineOfSight(proj)) continue;
            Vec3 toCaster = caster.getEyePosition().subtract(proj.position());
            if (toCaster.lengthSqr() < 1e-4) continue;
            double speed = Math.max(0.8, proj.getDeltaMovement().length());
            proj.setDeltaMovement(toCaster.normalize().scale(speed));
            proj.setOwner(p);
            if (school!=null) school.turn(proj,p,caster);
            if (proj instanceof SpellContact.Guided bullet) bullet.exile$turn(caster);
            proj.hurtMarked = true;
            proj.getPersistentData().putBoolean(RETURNED, true);
            p.serverLevel().sendParticles(ParticleTypes.ENCHANT, proj.getX(), proj.getY(), proj.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
            p.level().playSound(null, proj.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 1.5F);
            break;
        }
    }

    static int fanClouds(ServerPlayer p) {
        long now = p.level().getGameTime();
        var d = PerkAction.state(p);
        if (d.contains(FAN_AT) && now - d.getLong(FAN_AT) < FAN_COOLDOWN) return 0;
        Vec3 look = p.getLookAngle();
        Vec3 ahead = p.getEyePosition().add(look.scale(2.5));
        var clouds = p.level().getEntitiesOfClass(AreaEffectCloud.class,
                p.getBoundingBox().move(look.scale(2.5)).inflate(3.5));
        if (clouds.isEmpty()) return 0;
        int fanned = 0;
        for (AreaEffectCloud cloud : clouds) {
            var to=cloud.position().subtract(p.getEyePosition());
            if (to.lengthSqr()>25 || to.normalize().dot(look)<.55 || !TrackPerks.clearPath(p,cloud)) continue;
            var end=cloud.position().add(look.scale(4));
            var path=new net.minecraft.world.level.ClipContext(cloud.position(),end,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p);
            var stop=p.level().clip(path).getLocation();
            double travel=Math.max(0,cloud.position().distanceTo(stop)-.1);
            if (travel<.25) continue;
            float next = cloud.getRadius() * 0.5F;
            if (next < 0.4F) cloud.discard();
            else {
                cloud.setRadius(next);
                cloud.setPos(cloud.position().add(look.scale(travel)));
            }
            fanned++;
        }
        if (fanned==0) return 0;
        d.putLong(FAN_AT, now);
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, ahead.x, ahead.y, ahead.z, 10, 0.6, 0.3, 0.6, 0.08);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.8F, 1.3F);
        return fanned;
    }

    /** Rubber Soles: a slow put on before or with the shock comes off once the shock has landed. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0 || !NicheActs.real(p)
                || Resistances.against(e.getSource()) != Resist.LIGHTNING) return;
        if (ExileSkills.has(p,JUMP_START)) JumpStart.charge(p);
        if (ExileSkills.has(p,RUBBER_SOLES)) {
            PerkAction.start(p,SHOCKED,SHOCK_TICKS);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
    }

    /** Rubber Soles: a slow that comes after the shock never takes hold. */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getEffectInstance().getEffect().value() != MobEffects.MOVEMENT_SLOWDOWN.value()) return;
        if (shockedLately(p) && ExileSkills.has(p, RUBBER_SOLES)) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    static boolean shockedLately(ServerPlayer p) {
        return PerkAction.active(p,SHOCKED);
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
