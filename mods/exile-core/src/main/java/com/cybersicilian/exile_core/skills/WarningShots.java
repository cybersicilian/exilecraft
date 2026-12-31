package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashSet;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Follow only trained shots. Sample actual travel, including the last partial tick before impact. */
public final class WarningShots {
    private WarningShots() {}
    private static final WeakHashMap<Entity,Flight> flights=new WeakHashMap<>();
    private record Retreat(UUID target,long until) {}
    private static final WeakHashMap<Mob,Retreat> afraid=new WeakHashMap<>();

    public static void launch(ServerPlayer p,Entity shot) {
        if (NicheActs.real(p) && ExileSkills.has(p,WildPerks.WARNING_SHOT))
            flights.put(shot,new Flight(Characters.id(p),shot.position()));
    }

    public static void impact(Entity shot, HitResult hit) {
        var path=flights.remove(shot);
        if (path==null) return;
        if (hit instanceof net.minecraft.world.phys.EntityHitResult direct) path.warned.add(direct.getEntity().getUUID());
        path.pass(shot,hit.getLocation());
    }

    static void tick(ServerTickEvent.Post event) {
        if (flights.isEmpty()) return;
        flights.entrySet().removeIf(e->{
            var shot=e.getKey();
            return shot.isRemoved() || shot.tickCount>400 || !e.getValue().pass(shot,shot.position());
        });
    }

    static boolean retreats(Mob mob,ServerPlayer p) {
        var fear=afraid.get(mob);
        if (fear==null) return false;
        if (mob.level().getGameTime()>=fear.until()) {
            afraid.remove(mob);
            return false;
        }
        return Characters.is(p,fear.target());
    }

    static boolean missed(Vec3 from,Vec3 to,AABB bounds) {
        if (bounds.contains(from) || bounds.contains(to) || bounds.clip(from,to).isPresent()) return false;
        var near=bounds.inflate(WildPerks.NEAR_MISS);
        return near.contains(from) || near.contains(to) || near.clip(from,to).isPresent();
    }

    private static final class Flight {
        final UUID shooter;
        final HashSet<UUID> warned=new HashSet<>();
        Vec3 last;
        Flight(UUID who, Vec3 start) { shooter=who; last=start; }

        boolean pass(Entity shot,Vec3 end) {
            var p=Characters.awake(shot.getServer(),shooter);
            if (p==null || p.level()!=shot.level() || !ExileSkills.has(p,WildPerks.WARNING_SHOT)) return false;
            var start=last;
            last=end;
            if (start.distanceToSqr(end)<1e-6) return shot.tickCount<3;
            var level=p.serverLevel();
            var area=new AABB(start,end).inflate(WildPerks.NEAR_MISS);
            for (var mob:level.getEntitiesOfClass(Mob.class,area,m->m instanceof Enemy && m.getTarget()==p
                    && !m.getType().is(Tags.EntityTypes.BOSSES) && !warned.contains(m.getUUID()))) {
                var box=mob.getBoundingBox();
                if (!missed(start,end,box)) continue;
                var delta=end.subtract(start);
                double along=box.getCenter().subtract(start).dot(delta)/delta.lengthSqr();
                // Wait until it has passed the foe. A shot still approaching might hit next tick.
                if (along>1 || along<0) continue;
                var point=start.add(delta.scale(Math.clamp(along,0,1)));
                if (level.clip(new ClipContext(point,mob.getEyePosition(),ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,shot)).getType()!=HitResult.Type.MISS) continue;
                warned.add(mob.getUUID());
                afraid.put(mob,new Retreat(shooter,level.getGameTime()+60));
                mob.setTarget(null);
                var away=mob.position().subtract(p.position()).multiply(1,0,1).normalize().scale(6);
                mob.getNavigation().moveTo(mob.getX()+away.x,mob.getY(),mob.getZ()+away.z,1.1);
                level.playSound(null,mob.blockPosition(),SoundEvents.ARROW_HIT,SoundSource.HOSTILE,.6f,.6f);
            }
            return true;
        }
    }
}
