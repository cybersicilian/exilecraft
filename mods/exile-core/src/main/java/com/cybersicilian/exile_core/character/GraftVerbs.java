package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile.rules.implant.Appendages.Organ;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
import com.cybersicilian.exile_core.implant.Implants;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-side reflexes share species cooldowns across duplicate limbs. Never pass the whole donor species to Characters. */
public final class GraftVerbs {
    private GraftVerbs() {}
    public static void init() {
        CharacterVerbs.sight(GraftVerbs::sight);
        NeoForge.EVENT_BUS.register(new GraftVerbs());
    }

    private static boolean awake(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSleeping();
    }

    private static List<Entity> sight(ServerPlayer p) {
        if (!awake(p) || !p.isShiftKeyDown()) return List.of();
        var eye=Implants.appendages(p).at(Appendages.Site.BROW);
        if (eye==null) return List.of();
        int range=eye==Organ.CLAIM ? 16 : 24;
        return p.serverLevel().getEntities(p,p.getBoundingBox().inflate(range),
                e -> e.isAlive() && e.distanceToSqr(p)<=range*range && switch (eye) {
                    case CLAIM -> e instanceof ExperienceOrb || e instanceof ItemEntity;
                    case GRAVE -> e instanceof Mob && e.getType().is(EntityTypeTags.UNDEAD);
                    case HUNGER -> e instanceof Mob m && m.getTarget()==p;
                    default -> false;
                }).stream().limit(48).toList();
    }

    private static boolean foe(ServerPlayer p, Mob m) {
        return m instanceof Enemy && m.isAlive() && !m.isAlliedTo(p) && !m.getType().is(Tags.EntityTypes.BOSSES);
    }

    private static List<Mob> nearby(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(5),
                m -> foe(p,m) && m.distanceToSqr(p)<=25 && p.hasLineOfSight(m));
    }

    private static void puff(ServerPlayer p,Entity at,SimpleParticleType type) {
        p.serverLevel().sendParticles(type,at.getX(),at.getY()+.7,at.getZ(),16,.5,.35,.5,.04);
    }

    private static boolean fire(ServerPlayer p, Enum<?> source, int seconds) {
        String key="graft/"+source.name();
        if (!StrikeVerbs.ready(p,key)) return false;
        StrikeVerbs.spend(p,key,seconds*20);
        return true;
    }

    @SubscribeEvent
    public void hit(LivingDamageEvent.Post e) {
        if (e.getNewDamage()<=0) return;
        var src=e.getSource();
        if (src.getEntity()!=src.getDirectEntity()) return;
        if (e.getEntity() instanceof ServerPlayer p && awake(p) && src.getEntity() instanceof Mob m && foe(p,m)) {
            var body=Implants.appendages(p);
            if (body.has(Organ.COIL) && fire(p,Organ.COIL,8)) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,6),p);
                puff(p,m,ParticleTypes.CRIT);
            }
            if (body.has(Organ.SPORE) && fire(p,Organ.SPORE,15)) {
                for (var watcher : nearby(p)) if (watcher.getTarget()==p) watcher.setTarget(null);
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,60,0,false,false));
                puff(p,p,ParticleTypes.SPORE_BLOSSOM_AIR);
            }
        }
        ServerPlayer p=StrikeVerbs.swing(src);
        if (p==null || !awake(p) || !(e.getEntity() instanceof Mob m) || !foe(p,m)) return;
        if (p.isOnFire() && Implants.appendages(p).has(Organ.EMBER) && fire(p,Organ.EMBER,6)) {
            m.igniteForSeconds(6);
            p.clearFire();
            puff(p,m,ParticleTypes.FLAME);
        }
        if (!p.getMainHandItem().isEmpty()) return;
        var limbs=Implants.limbs(p);
        if (limbs.has(Kind.KRAKENI) && fire(p,Kind.KRAKENI,6)) {
            m.setDeltaMovement(p.position().subtract(m.position()).normalize().scale(.85).add(0,.28,0));
            m.hurtMarked=true;
            puff(p,m,ParticleTypes.SQUID_INK);
        }
        if (limbs.has(Kind.CARCINI) && m.isUsingItem() && fire(p,Kind.CARCINI,5)) {
            m.stopUsingItem();
            m.setTarget(null);
            puff(p,m,ParticleTypes.CRIT);
        }
    }

    @SubscribeEvent
    public void impact(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof EntityHitResult h) || !(h.getEntity() instanceof ServerPlayer p)
                || !awake(p) || !p.isShiftKeyDown() || !Implants.appendages(p).has(Organ.RING)
                || !(e.getProjectile() instanceof Arrow arrow) || !(arrow.getOwner() instanceof Mob shooter)
                || !foe(p,shooter) || !fire(p,Organ.RING,5)) return;
        Vec3 back=shooter.getEyePosition().subtract(arrow.position()).normalize();
        e.setCanceled(true);
        arrow.setOwner(p);
        arrow.shoot(back.x,back.y,back.z,2.4F,0);
        arrow.hurtMarked=true;
        puff(p,p,ParticleTypes.ENCHANTED_HIT);
    }

    @SubscribeEvent
    public void jump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !awake(p) || !p.isShiftKeyDown()
                || !Implants.appendages(p).has(Organ.ORBIT)) return;
        var flock=nearby(p);
        if (flock.isEmpty() || !fire(p,Organ.ORBIT,12)) return;
        for (var m : flock) {
            m.addEffect(new MobEffectInstance(MobEffects.LEVITATION,40,2),p);
            puff(p,m,ParticleTypes.END_ROD);
        }
    }

    @SubscribeEvent
    public void land(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !awake(p) || p.isShiftKeyDown() || e.getDistance()<3
                || !Implants.limbs(p).has(Kind.RANARI) || !fire(p,Kind.RANARI,5)) return;
        e.setDamageMultiplier(0);
        p.setDeltaMovement(p.getDeltaMovement().multiply(1,0,1).add(0,.74,0));
        p.hurtMarked=true;
        puff(p,p,ParticleTypes.HAPPY_VILLAGER);
    }

    @SubscribeEvent
    public void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !awake(p) || !p.isShiftKeyDown()) return;
        if (p.isUnderWater() && p.getAirSupply()<80 && Implants.limbs(p).has(Kind.MERROW)
                && fire(p,Kind.MERROW,20)) {
            p.setAirSupply(p.getMaxAirSupply());
            p.setDeltaMovement(p.getDeltaMovement().add(0,1.2,0));
            p.hurtMarked=true;
            puff(p,p,ParticleTypes.BUBBLE);
        }
        if (p.fallDistance>1 && !p.onGround() && !p.isFallFlying() && !p.getAbilities().flying && !p.isInWater()
                && Implants.appendages(p).has(Organ.GALE) && fire(p,Organ.GALE,8)) {
            p.fallDistance=0;
            p.setDeltaMovement(p.getLookAngle().multiply(1,0,1).normalize().scale(1.1).add(0,.24,0));
            p.hurtMarked=true;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60,0));
            puff(p,p,ParticleTypes.CLOUD);
        }
    }
}
