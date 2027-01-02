package com.cybersicilian.exile_core.defense;

import static com.cybersicilian.exile_core.defense.FortPlan.Effect.*;
import static com.cybersicilian.exile_core.defense.FortPlan.Job.*;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Active effects are server authoritative. A charge is spent only on a valid target. */
final class FortActions {
    private static final String MARK = "exile_core_fort_mark";
    private FortActions() {}

    static boolean marked(Mob m, ServerLevel level) {
        return m.getPersistentData().getLong(MARK)>level.getGameTime();
    }

    private static void mark(Mob target, ServerLevel level, int duration) {
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING,duration));
        var tag=target.getPersistentData();
        tag.putLong(MARK,Math.max(tag.getLong(MARK),level.getGameTime()+duration));
    }

    static void run(ServerLevel level, TurretBlockEntity be, Fortification site) {
        var pos=be.getBlockPos();
        var plan=site.plan();
        var job=plan.job();
        var drive=pos.offset(site.point('!'));
        var source=Vec3.atCenterOf(drive).add(0,job==GRAVE?-1:job==COMMAND?2:job==FROST?7:1,0);
        if (job==SEISMIC) return; // Dig events drive the drums.
        var centre=Vec3.atCenterOf(pos);
        double range=site.radius();
        var box=new AABB(pos).inflate(range);
        int power=site.has(RUNE)?2:1;
        if (job==SHIELD || job==COMMAND) {
            if (site.broken(job==SHIELD?'A':'R')) range/=2;
            double radius=range;
            var shots=level.getEntitiesOfClass(Projectile.class,box,p -> p.isAlive() && p.getOwner() instanceof Enemy
                    && p.position().distanceToSqr(centre)<radius*radius && p.getDeltaMovement().dot(centre.subtract(p.position()))>0);
            shots.sort(Comparator.comparingDouble(p -> p.position().distanceToSqr(centre)));
            if (!shots.isEmpty()) {
                if (!pay(level,be,site)) return;
                for (var shot : shots.subList(0,Math.min(shots.size(),power*(job==COMMAND?6:3)))) {
                    path(level,source,shot.position(),ParticleTypes.END_ROD);
                    if (site.has(LINK) && shot.getOwner() instanceof Mob owner) mark(owner,level,120);
                    shot.discard();
                }
                pulse(level,be,site,drive);
                return;
            }
            if (job==SHIELD) return;
        }
        double radius=range;
        var sight=job==WATCH || job==GATE ? centre.add(0,.7,0) : source;
        var foes=level.getEntitiesOfClass(Mob.class,box,m -> m instanceof Enemy && m.isAlive()
                && m.position().distanceToSqr(centre)<=radius*radius
                && (job==GATE || TurretBlockEntity.inSight(level,sight,m.getBoundingBox().getCenter())));
        foes.sort(Comparator.comparingDouble(m -> m.position().distanceToSqr(centre)));
        if (site.has(LINK)) foes.sort(Comparator.comparing(m -> !marked(m,level)));
        if (job==GATE) {
            boolean open=foes.isEmpty();
            boolean moved=false;
            for (var gate : site.positions('G',pos)) {
                // The drawing permits the fence-gates palette. Never force an unloaded
                // cell, a powered gate or a modded substitute with a different control API.
                if (!level.hasChunkAt(gate)) continue;
                var state=level.getBlockState(gate);
                if (!state.is(BlockTags.FENCE_GATES) || !(state.getBlock() instanceof FenceGateBlock)
                        || state.getValue(FenceGateBlock.POWERED)
                        || state.getValue(FenceGateBlock.OPEN)==open) continue;
                if (!level.setBlock(gate,state.setValue(FenceGateBlock.OPEN,open),3)) continue;
                level.playSound(null,gate,open?SoundEvents.FENCE_GATE_OPEN:SoundEvents.FENCE_GATE_CLOSE,SoundSource.BLOCKS,1,1);
                be.parts().pulse(be,TurretBlockEntity.KICK);
                moved=true;
            }
            if (moved) {
                site.readings.pulse(be,site.interval());
                site.moved(be);
            }
            return;
        }
        if (foes.isEmpty()) return;
        if (plan.fuel()!=null && !pay(level,be,site)) return;
        int n=switch (job) {
            case COMMAND -> 12;
            case WATCH -> 3;
            case FROST -> 5*power;
            case STORM, GRAVE -> power;
            default -> 1;
        };
        for (var m : foes.subList(0,Math.min(n,foes.size()))) {
            Vec3 end=m.getBoundingBox().getCenter();
            switch (job) {
                case WATCH, COMMAND -> {
                    mark(m,level,site.has(LINK)?180:80);
                    path(level,sight,end,ParticleTypes.END_ROD);
                }
                case FROST -> {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,80,power));
                    path(level,source,end,ParticleTypes.SNOWFLAKE);
                }
                case STORM -> {
                    path(level,source,end,ParticleTypes.ELECTRIC_SPARK);
                    m.hurt(level.damageSources().lightningBolt(),12);
                }
                case GRAVE -> {
                    site.summon(source,m);
                    path(level,source,end,ParticleTypes.SOUL);
                }
                default -> { }
            }
        }
        if (job==WATCH && foes.stream().anyMatch(TurretBlockEntity::raider) && site.raiseAlarm(level.getGameTime()))
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new FortAlarm(level,drive));
        if (job==GRAVE) level.playSound(null,drive,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.7f,.6f);
        pulse(level,be,site,drive);
    }

    static void dig(ServerLevel level, BlockPos at) {
        for (var pos : ListeningDrums.stations(level)) {
            if (pos.distSqr(at)>104*104 || !level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof TurretBlockEntity be)) continue;
            var site=be.fort();
            if (!site.online() || site.plan().job()!=SEISMIC || !site.ready(level.getGameTime())) continue;
            int reach=site.radius();
            var drums=site.positions('D',pos);
            long intact=drums.stream().filter(p -> level.hasChunkAt(p) && level.getBlockState(p).is(DefenseRegistry.LISTENING_DRUM.get())).count();
            if (intact==0 || pos.distSqr(at)>reach*reach*intact/drums.size()) continue;
            site.fired(level.getGameTime());
            for (var p : drums) if (level.hasChunkAt(p) && level.getBlockEntity(p) instanceof ListeningDrumBlockEntity drum
                    && !ListeningDrums.hearing(level,at).contains(p)) drum.hear(at);
            var tip=Vec3.atCenterOf(at);
            path(level,Vec3.atCenterOf(pos).add(0,1,0),tip,ParticleTypes.WAX_ON);
            for (var m:level.getEntitiesOfClass(Mob.class,new AABB(at).inflate(4),m -> m instanceof Enemy))
                mark(m,level,site.has(LINK)?180:80);
            pulse(level,be,site,pos.offset(site.point('!')));
        }
    }

    /** A failed withdrawal must clear on resupply, even if the station is now idle.
     * Probe only a loaded magazine, with the same face and filters as the debit. */
    static boolean restocked(ServerLevel level,TurretBlockEntity be,Fortification site) {
        var fuel=site.plan().fuel();
        if (fuel==null || site.reserve.left()>0) return true;
        var below=be.getBlockPos().below();
        if (!level.hasChunkAt(below)) return false;
        return restocked(fuel,level.getCapability(Capabilities.ItemHandler.BLOCK,below,net.minecraft.core.Direction.UP));
    }

    static boolean restocked(com.cybersicilian.exile_core.multiblock.service.BatchFuel fuel,
                             net.neoforged.neoforge.items.IItemHandler supply) {
        if (supply==null) return false;
        for (int slot=0;slot<supply.getSlots();slot++) {
            if (fuel.accepts(supply.extractItem(slot,1,true))) return true;
        }
        return false;
    }

    private static boolean pay(ServerLevel level, TurretBlockEntity be, Fortification site) {
        site.readings.supplyChecked=true;
        var supply=level.getCapability(Capabilities.ItemHandler.BLOCK,be.getBlockPos().below(),net.minecraft.core.Direction.UP);
        boolean paid=site.reserve.pay(site.plan().fuel(),supply);
        if (!paid) site.shortage(be,true);
        if (paid) be.setChanged();
        return paid;
    }

    private static void pulse(ServerLevel level,TurretBlockEntity be,Fortification site,BlockPos drive) {
        site.readings.pulse(be,site.interval());
        site.moved(be);
        be.parts().pulse(be,TurretBlockEntity.KICK);
        level.sendParticles(ParticleTypes.ENCHANT,drive.getX()+.5,drive.getY()+1,drive.getZ()+.5,10,.4,.3,.4,.1);
    }

    private static void path(ServerLevel level,Vec3 from,Vec3 to,ParticleOptions kind) {
        int steps=(int)Math.min(18,from.distanceTo(to)*2);
        for (int i=0;i<steps;i++) {
            var p=from.lerp(to,(double)i/steps);
            level.sendParticles(kind,p.x,p.y,p.z,1,.06,.06,.06,0);
        }
    }
}
