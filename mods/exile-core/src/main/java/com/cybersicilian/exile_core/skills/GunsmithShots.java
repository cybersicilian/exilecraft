package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static com.cybersicilian.exile_core.skills.GunsmithingPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** A paid treatment travels on the projectile. A spare stack, a hand swap or another pellet cannot lend it effects. */
public final class GunsmithShots {
    private static final String BRACE = "exile_swivel";
    private static final String ROUND = "exile_fired_round";
    private GunsmithShots() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, GunsmithShots::hit);
        NeoForge.EVENT_BUS.addListener(GunsmithShots::coating);
        NeoForge.EVENT_BUS.addListener(GunsmithShots::blast);
    }

    private static boolean vehicle(ServerPlayer p) {
        return p.getVehicle() instanceof AbstractMinecart || p.getVehicle() instanceof Boat;
    }

    static boolean canBrace(PerkAction c) {
        return supported(c.h) && !com.cybersicilian.exile_core.compat.guns.Firearms.sidearm(c.h)
                && (tag(c.h).contains(BRACE) || vehicle(c.p) || c.edit() && c.p.distanceToSqr(c.b.getCenter())<=9
                && (c.s.is(BlockTags.WALLS) || c.s.is(BlockTags.FENCES)));
    }

    static boolean brace(PerkAction c) {
        if (tag(c.h).contains(BRACE)) {
            CustomData.update(DataComponents.CUSTOM_DATA,c.h,t -> t.remove(BRACE));
            return c.say("Released");
        }
        CompoundTag base = new CompoundTag();
        base.putString("world",c.l.dimension().location().toString());
        if (vehicle(c.p)) base.putUUID("vehicle",c.p.getVehicle().getUUID());
        else base.putLong("wall",c.b.asLong());
        CustomData.update(DataComponents.CUSTOM_DATA,c.h,t -> t.put(BRACE,base));
        return c.say("Braced");
    }

    static boolean mounted(ServerPlayer p) {
        ItemStack gun = com.cybersicilian.exile_core.event.CombatEvents.isGun(p.getMainHandItem())
                ? p.getMainHandItem() : p.getOffhandItem();
        if (!com.cybersicilian.exile_core.event.CombatEvents.isGun(gun)) return false;
        var data = tag(gun);
        return data.contains(BRACE) && braced(p, data.getCompound(BRACE));
    }

    private static boolean braced(ServerPlayer p,CompoundTag base) {
        if (!base.getString("world").equals(p.level().dimension().location().toString())) return false;
        if (base.hasUUID("vehicle")) return vehicle(p) && p.getVehicle().getUUID().equals(base.getUUID("vehicle"));
        if (!base.contains("wall")) return false;
        var pos = BlockPos.of(base.getLong("wall"));
        if (p.distanceToSqr(pos.getCenter())>9 || !allowed(p,pos)) return false;
        var support = p.level().getBlockState(pos);
        return support.is(BlockTags.WALLS) || support.is(BlockTags.FENCES);
    }

    static boolean canTip(PerkAction c) {
        return supported(c.h) && FieldShots.loaded(c.p,c.h) && !metalTraitOf(c.o).isEmpty() && !tag(c.h).contains(METAL_KEY);
    }

    static boolean tip(PerkAction c) {
        String metal = metalTraitOf(c.o);
        CustomData.update(DataComponents.CUSTOM_DATA,c.h,t -> t.putString(METAL_KEY,metal));
        c.o.consume(1,c.p);
        return c.say(metal);
    }

    static boolean canCoat(PerkAction c) {
        if (!supported(c.h) || !FieldShots.loaded(c.p,c.h) || tag(c.h).contains(COATED_KEY)
                || !(c.o.is(Items.POTION) || c.o.is(Items.SPLASH_POTION) || c.o.is(Items.LINGERING_POTION))) return false;
        var potion = c.o.get(DataComponents.POTION_CONTENTS);
        return potion!=null && potion.hasEffects();
    }

    static boolean coat(PerkAction c) {
        var dose = new ItemStack(Items.POTION);
        dose.set(DataComponents.POTION_CONTENTS,c.o.get(DataComponents.POTION_CONTENTS));
        CustomData.update(DataComponents.CUSTOM_DATA,c.h,t -> t.put(COATED_KEY,dose.save(c.p.registryAccess())));
        if (!c.p.isCreative()) {
            c.o.shrink(1);
            give(c.p,new ItemStack(Items.GLASS_BOTTLE));
        }
        return true;
    }

    static boolean canTune(PerkAction c) {
        return c.edit() && isResonanceBench(c.s) && supported(c.h) && FieldShots.loaded(c.p,c.h)
                && CrystalGrowth.chip(c.o) && !tag(c.o).contains(CrystalGrowth.CORE) && !tag(c.h).contains(RESONANT_KEY);
    }

    static boolean tune(PerkAction c) {
        var school = CrystalGrowth.school(c.o).id();
        CustomData.update(DataComponents.CUSTOM_DATA,c.h,t -> t.putString(RESONANT_KEY,school));
        c.o.consume(1,c.p);
        return c.say(school);
    }

    static Vec3 pattern(Vec3 initial, Vec3 aim, double spread, double speed) {
        double length = initial.length();
        if (length<.0001 || aim.lengthSqr()<.0001) return initial;
        var axis = aim.normalize();
        var ray = axis.lerp(initial.scale(1/length),spread);
        return ray.lengthSqr() < .0001 ? initial : ray.normalize().scale(length*speed);
    }

    static void transfer(ItemStack gun,CompoundTag shot) {
        var data = tag(gun);
        shot.putBoolean(ROUND,true);
        if (data.getBoolean(AlongsidePerks.SAFETY)) shot.putBoolean(AlongsidePerks.SAFETY,true);
        if (data.contains(LOAD_KEY)) shot.putString(LOAD_KEY,data.getString(LOAD_KEY));
        if (!data.contains(METAL_KEY) && !data.contains(RESONANT_KEY) && !data.contains(COATED_KEY)
                && !data.contains("exile_tested")) return;
        CustomData.update(DataComponents.CUSTOM_DATA,gun,remaining -> {
            for (var key : new String[]{METAL_KEY,RESONANT_KEY,COATED_KEY}) {
                if (remaining.contains(key)) shot.put(key,remaining.get(key).copy());
                remaining.remove(key);
            }
            remaining.remove("exile_tested");
        });
    }

    /** Called before the first projectile tick, including paired rounds, either hand and Fan the Hammer. */
    public static boolean fire(ServerPlayer p,Entity shot,ItemStack gun) {
        var data = tag(gun);
        boolean mount = data.contains(BRACE) && braced(p,data.getCompound(BRACE));
        double width = switch (data.getString(CHOKE_KEY)) {
            case "tight" -> .4;
            case "wide" -> 1.8;
            default -> 1;
        };
        if (mount) width *= has(p, SWIVEL_MOUNT) ? .25 : .5;
        if (marked(gun,"wadding") && p.getXRot()>=15) width *= .35;
        double speed = switch (data.getString(LOAD_KEY)) {
            case "light" -> .7;
            case "heavy" -> 1.3;
            default -> 1;
        };
        if (width!=1 || speed!=1) shot.setDeltaMovement(pattern(shot.getDeltaMovement(),p.getLookAngle(),width,speed));
        transfer(gun,shot.getPersistentData());
        return mount;
    }

    public static boolean protectedAlly(ServerPlayer shooter,Entity target,Entity shot) {
        return shot!=null && shot!=shooter && shot.getPersistentData().getBoolean(AlongsidePerks.SAFETY)
                && (SentinelPerks.ally(shooter,target) || shooter.isAlliedTo(target));
    }

    private static void hit(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount()<=0 || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        var shot = e.getSource().getDirectEntity();
        if (shot==null || shot==p || !shot.getPersistentData().getBoolean(ROUND)) return;
        var target=e.getEntity();
        var data=shot.getPersistentData();
        if (protectedAlly(p,target,shot)) { e.setCanceled(true); return; }
        float damage=e.getAmount();
        if ("heavy".equals(data.getString(LOAD_KEY))) {
            damage *= 1.25f;
            target.knockback(.5,p.getX()-target.getX(),p.getZ()-target.getZ());
        } else if ("light".equals(data.getString(LOAD_KEY))) damage *= .85f;
        if (SentinelPerks.ally(p,target) || p.isAlliedTo(target)) { e.setAmount(damage); return; }
        switch (data.getString(METAL_KEY)) {
            case "silver" -> { if (target.getType().is(EntityTypeTags.UNDEAD)) damage *= 1.35f; }
            case "lead" -> target.knockback(.7,p.getX()-target.getX(),p.getZ()-target.getZ());
            case "copper" -> damage += 1.5f;
            case "iron" -> fx(target,MobEffects.MOVEMENT_SLOWDOWN,60);
            case "gold" -> fx(target,MobEffects.GLOWING,160);
            case "steel" -> fx(target,MobEffects.WEAKNESS,80);
        }
        data.remove(METAL_KEY);
        if (data.contains(RESONANT_KEY)) {
            var school=School.byId(data.getString(RESONANT_KEY));
            data.remove(RESONANT_KEY);
            if (school.isPresent()) {
                var schools=EnumSet.of(school.get());
                damage+=CrystalCasting.shard(p,target,schools);
                Spellcraft.mark(p,schools);
                Cue.burst(p.serverLevel(),target.getEyePosition(),SoundEvents.AMETHYST_CLUSTER_BREAK,.8f,1.4f,ParticleTypes.END_ROD,8);
            }
        }
        e.setAmount(damage);
    }

    private static void coating(LivingDamageEvent.Post e) {
        if (e.getNewDamage()<=0 || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        var shot=e.getSource().getDirectEntity();
        var target=e.getEntity();
        if (shot==null || shot==p || target==p || p.isAlliedTo(target) || SentinelPerks.ally(p,target)) return;
        var data=shot.getPersistentData();
        if (!data.getBoolean(ROUND) || !data.contains(COATED_KEY)) return;
        var dose=ItemStack.parseOptional(p.registryAccess(),data.getCompound(COATED_KEY));
        data.remove(COATED_KEY);
        var effects=dose.get(DataComponents.POTION_CONTENTS);
        if (effects!=null) effects.forEachEffect(effect -> {
            var type=effect.getEffect().value();
            if (type.isInstantenous()) type.applyInstantenousEffect(shot,p,target,effect.getAmplifier(),1.0);
            else target.addEffect(new MobEffectInstance(effect),p);
        });
    }

    static void fireCannon(ServerPlayer p,ItemStack gun) {
        if (p.getCooldowns().isOnCooldown(gun.getItem()) || net.minecraft.world.item.CrossbowItem.isCharged(gun)) return;
        var shell=new Snowball(p.serverLevel(),p);
        shell.setItem(new ItemStack(Items.FIRE_CHARGE));
        shell.getPersistentData().putBoolean(HAND_CANNON_KEY,true);
        shell.shootFromRotation(p,p.getXRot(),p.getYRot(),0,1.75f,0);
        if (!p.serverLevel().addFreshEntity(shell)) return;
        var dir=p.getLookAngle();
        double recoil = has(p, HAND_CANNON) ? .3 : .45;
        p.push(-dir.x * recoil, .12, -dir.z * recoil);
        p.hurtMarked=true;
        p.getCooldowns().addCooldown(gun.getItem(),80);
        gun.consume(1,p);
    }

    private static void blast(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball shell) || !shell.getPersistentData().getBoolean(HAND_CANNON_KEY)
                || !(shell.getOwner() instanceof ServerPlayer p) || shell.level()!=p.level()) return;
        var v=shell.getDeltaMovement();
        var center=e.getRayTraceResult().getLocation().subtract(v.normalize().scale(.1));
        e.setCanceled(true);
        shell.discard();
        var level=p.serverLevel();
        Cue.burst(level,center,SoundEvents.GENERIC_EXPLODE.value(),1,.8f,ParticleTypes.EXPLOSION,3);
        for (var target:level.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(3),
                t -> t!=p && t.isAlive() && !SentinelPerks.ally(p,t) && !p.isAlliedTo(t) && t.distanceToSqr(center)<=9)) {
            var sight=new ClipContext(center,target.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p);
            if (level.clip(sight).getType()!=HitResult.Type.MISS) continue;
            target.hurt(level.damageSources().thrown(shell,p),16);
            target.knockback(1.4,center.x-target.getX(),center.z-target.getZ());
        }
    }
}
