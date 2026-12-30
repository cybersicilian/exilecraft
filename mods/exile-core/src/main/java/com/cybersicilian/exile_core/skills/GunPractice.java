package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.compat.guns.NtglPerks;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Per-weapon practice and short-lived burst state. No damage multipliers or changes to other projectiles. */
public final class GunPractice {
    private GunPractice() {}
    private record Group(ResourceKey<Level> world, BlockPos block, BlockPos origin, int hits) {}
    private record Burst(long last, int shots) {}
    private static final Map<ItemStack,Group> groups = new WeakHashMap<>();
    private static final Map<ItemStack,Burst> bursts = new WeakHashMap<>();

    public static void fire(ServerPlayer p, ItemStack gun, Entity shot, boolean sidearm, double gravity) {
        if (gun.isEmpty()) return;
        Vec3 v = shot.getDeltaMovement();
        if (v.lengthSqr() < .0001) return;
        if (has(p,GunneryRest.REST) && GunneryRest.rested(p)) v = p.getLookAngle().scale(v.length());
        if (!sidearm && has(p,"gunnery.sight_in")) {
            shot.getPersistentData().putLong("exile_fired_from",p.blockPosition().asLong());
            int range = tag(gun).getInt("rangeBlocks");
            // NTGL moves once before applying gravity. Keep natural drop beyond the calibrated distance.
            if (range > 0 && range <= 96 && gravity < 0 && v.horizontalDistance() > .01 && p.isShiftKeyDown()) {
                double ticks = Math.min(40, range / v.horizontalDistance());
                v = v.add(0, -.5 * gravity * Math.max(0, ticks - 1), 0);
            }
        }
        shot.setDeltaMovement(v);
        if (name(gun).equals("gatling") && has(p,"gunnery.spin_up")) screen(p,gun);
    }

    public static void strike(ServerPlayer p, ItemStack gun, Entity shot, BlockPos hit) {
        if (!has(p,"gunnery.sight_in") || !shot.getPersistentData().contains("exile_fired_from")) return;
        var from = BlockPos.of(shot.getPersistentData().getLong("exile_fired_from"));
        shot.getPersistentData().remove("exile_fired_from");
        int range = (int)Math.round(Math.hypot(hit.getX()-from.getX(),hit.getZ()-from.getZ()));
        if (range < 3 || range > 96) return;
        var world = p.level().dimension();
        var last = groups.get(gun);
        int count = last != null && last.world == world && last.origin.equals(from) && last.block.equals(hit)
                ? last.hits + 1 : 1;
        if (count < 3) groups.put(gun,new Group(world,hit.immutable(),from,count));
        else {
            groups.remove(gun);
            CustomData.update(DataComponents.CUSTOM_DATA,gun,t -> t.putInt("rangeBlocks",range));
        }
        tell(p,p,count == 3 ? "✓ " + range + " m" : count + "/3");
    }

    static void sight(ServerPlayer p) {
        if (!p.isShiftKeyDown() || !has(p,"gunnery.windage") || !FieldShots.ntgl()) return;
        var gun = p.getMainHandItem();
        if (!NtglPerks.weapon(gun)) return;
        var eye = p.getEyePosition();
        var aim = p.getLookAngle();
        var area = p.getBoundingBox().expandTowards(aim.scale(64)).inflate(4);
        var targets = p.level().getEntitiesOfClass(Mob.class,area,m -> m instanceof Enemy && m.isAlive()
                && m.getDeltaMovement().horizontalDistanceSqr() > .0004 && eye.distanceToSqr(m.getEyePosition()) <= 4096
                && m.getEyePosition().subtract(eye).normalize().dot(aim) > .995 && p.hasLineOfSight(m));
        var foe = targets.stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(p))).orElse(null);
        if (foe == null) return;
        double speed = NtglPerks.shotSpeed(p,gun);
        if (speed <= .01) return;
        var centre = foe.getBoundingBox().getCenter();
        var marker = centre.add(foe.getDeltaMovement().multiply(1,0,1).scale(Math.min(20,eye.distanceTo(centre)/speed)));
        p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,marker.x,marker.y,marker.z,1,0,0,0,0);
    }

    // Only a live burst can intercept arrows. A pause over three seconds requires spinning up again.
    private static void screen(ServerPlayer p,ItemStack gun) {
        long now = p.level().getGameTime();
        var last = bursts.get(gun);
        int n = last == null || now < last.last || now - last.last > (last.shots >= 3 ? 60 : 20)
                ? 1 : Math.min(3,last.shots+1);
        bursts.put(gun,new Burst(now,n));
        if (n < 3) return;
        for (var a : near(p,AbstractArrow.class,7)) {
            if (a instanceof ThrownTrident || !(a.getOwner() instanceof Mob m) || !(m instanceof Enemy)
                    || m.isAlliedTo(p) || !p.hasLineOfSight(a)) continue;
            var relative = a.position().subtract(p.getEyePosition());
            if (relative.normalize().dot(p.getLookAngle()) < .75 || relative.dot(a.getDeltaMovement()) >= 0) continue;
            a.setDeltaMovement(0,-.25,0);
            a.hurtMarked = true;
            p.serverLevel().sendParticles(ParticleTypes.CRIT,a.getX(),a.getY(),a.getZ(),4,.1,.1,.1,.01);
        }
    }
}
