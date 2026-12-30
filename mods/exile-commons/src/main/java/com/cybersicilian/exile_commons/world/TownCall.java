package com.cybersicilian.exile_commons.world;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/** A resident goes to cover for a warning, or out to see a show. Cover takes precedence. */
final class TownCall extends Goal {
    private static final String UNTIL = "exile_call_until", COVER = "exile_call_cover";
    private final TownspersonEntity person;
    private long retry;

    TownCall(TownspersonEntity person) {
        this.person = person;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    static void show(net.minecraft.world.entity.projectile.FireworkRocketEntity rocket,
                     net.minecraft.server.level.ServerPlayer p, boolean finale) {
        var level = p.serverLevel();
        var towns = SettlementData.get(p.server);
        if (finale) towns.townAt(level,p.blockPosition()).or(() -> towns.nearest(level,p.blockPosition(),48))
                .ifPresent(t -> call(level,t,false,level.getGameTime()+600));
        if (!com.cybersicilian.exile_core.skills.ExileSkills.has(p,
                com.cybersicilian.exile_core.skills.OddJobsWaveThreePerks.CROWD_PLEASER)) return;
        var who = com.cybersicilian.exile_core.character.Characters.id(p);
        String key = "exile_last_show_" + who;
        for (var e : level.getEntitiesOfClass(TownspersonEntity.class,rocket.getBoundingBox().inflate(64,96,64),
                e -> e.isAlive() && !e.isSleeping() && e.hasLineOfSight(rocket))) {
            var data = e.getPersistentData();
            if (data.getLong(key) > level.getGameTime()) continue;
            e.town(level).flatMap(t -> t.settlement.person(e.getUUID())).ifPresent(person -> {
                person.feel(who,com.cybersicilian.exile_commons.town.Relationship.Event.IMPRESSED);
                towns.setDirty();
                data.putLong(key,level.getGameTime()+1200);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,e.getX(),e.getEyeY()+.3,
                        e.getZ(),2,.15,.1,.15,0);
            });
        }
    }

    static void call(ServerLevel level, SettlementData.Town town, boolean cover, long until) {
        for (var resident : town.settlement.people) {
            if (!(level.getEntity(resident.id) instanceof TownspersonEntity person) || !person.isAlive()) continue;
            var tag = person.getPersistentData();
            if (!cover && tag.getBoolean(COVER) && tag.getLong(UNTIL) > level.getGameTime()) continue;
            tag.putLong(UNTIL, until);
            tag.putBoolean(COVER, cover);
            if (person.isSleeping() && (!cover || level.canSeeSky(person.blockPosition()))) person.stopSleeping();
        }
    }

    @Override public boolean canUse() {
        return person.getPersistentData().getLong(UNTIL) > person.level().getGameTime()
                && !person.isPassenger() && !person.isSleeping();
    }

    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public void stop() { person.getNavigation().stop(); }
    @Override public void start() { retry = 0; stop(); tick(); }

    @Override public void tick() {
        if (!(person.level() instanceof ServerLevel level) || level.getGameTime() < retry) return;
        retry = level.getGameTime() + 20;
        boolean cover = person.getPersistentData().getBoolean(COVER);
        if (level.canSeeSky(person.blockPosition()) != cover) {
            person.getNavigation().stop();
            return;
        }
        if (!person.getNavigation().isDone()) return;
        Set<BlockPos> spots = new LinkedHashSet<>();
        if (cover && person.bed() != null) add(level, person.bed(), true, 2, spots);
        add(level, person.blockPosition(), cover, 10, spots);
        if (person.home() != null) add(level, person.home(), cover, 5, spots);
        var path = spots.isEmpty() ? null : person.getNavigation().createPath(spots, 0);
        if (path != null) person.getNavigation().moveTo(path, 1.1);
        else retry += 60;
    }

    private static void add(ServerLevel level, BlockPos center, boolean cover, int range, Set<BlockPos> spots) {
        int limit = spots.size() + 12;
        for (var q : BlockPos.withinManhattan(center, range, 2, range)) {
            if (level.hasChunkAt(q) && level.canSeeSky(q) != cover && ShopFronts.walkable(level, q)
                    && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP))
                spots.add(q.immutable());
            if (spots.size() >= limit) break;
        }
    }
}
