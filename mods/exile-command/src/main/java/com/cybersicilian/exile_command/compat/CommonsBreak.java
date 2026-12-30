package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.work.Work;
import com.cybersicilian.exile_command.role.work.WorkLoad;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.WorkerContacts;
import com.cybersicilian.exile_commons.town.WorkerDay;
import com.cybersicilian.exile_commons.town.WorkerDay.Break;
import com.cybersicilian.exile_commons.town.Workforce;
import com.cybersicilian.exile_commons.world.CampInvitations;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.PathfinderMob;

/** A personal errand between jobs. No reservations or temporary food in hand. Interruption costs nothing. */
public final class CommonsBreak extends Work {
    private static final int PUBLIC_RANGE = 8, SEARCH = 12, RETRY = 240;
    private long next, day;
    private int linger;
    private Break reason = Break.NONE;
    private BlockPos at;
    private UUID town, peer;

    public CommonsBreak(PathfinderMob mob) { super(mob); }

    private static Townsperson free(Settlement town, UUID id) {
        return town.person(id).filter(p -> Workforce.held(town, p).isEmpty()).orElse(null);
    }

    private boolean available(Settlement town, TownspersonEntity other) {
        if (other == mob || other.isBaby() || other.getTarget() != null || other.chatting().on() || !other.isAlive() || other.isSleeping() || other.isPassenger() || other.isBound()
                || other.hasData(CommandRegistries.ORDER) || Roles.station(other).isPresent()
                || !Roles.task(other).free() || mob.distanceToSqr(other) > SEARCH * SEARCH) return false;
        var person = free(town, other.getUUID());
        return person != null && !person.routine.visited(town.day);
    }

    @Override public boolean find() {
        var level = (ServerLevel) mob.level();
        long now = level.getGameTime();
        if (now < next && next - now <= RETRY) return false;
        next = now + RETRY;
        if (!(mob instanceof TownspersonEntity self) || self.chatting().on() || self.isBound() || self.isBaby() || WorkLoad.recorded(mob)
                || !CommonsRoles.workPhase(level, mob)) return false;
        var t = CommonsRoles.residentTown(level, mob).orElse(null);
        if (t == null) return false;
        var s = t.settlement;
        var p = free(s, mob.getUUID());
        if (p == null) return false;
        reason = WorkerDay.choice(p, s.day);
        day = s.day;
        town = s.id;
        peer = null;
        linger = 0;
        switch (reason) {
            case NONE -> { return false; }
            case BITE -> at = CoreStores.source(level, t.center, PUBLIC_RANGE, CampInvitations::plainMeal).orElse(null);
            case REST -> at = self.bed() == null ? t.center : self.bed();
            case COMPANY -> {
                var ties = WorkerContacts.of(s, p);
                var neighbour = level.getEntitiesOfClass(TownspersonEntity.class, mob.getBoundingBox().inflate(SEARCH),
                        other -> available(s, other) && ties.tie(other.getUUID()) != WorkerContacts.Tie.RIVAL).stream()
                        .min(Comparator.comparingInt((TownspersonEntity other) ->
                                        -ties.preference(other.getUUID(), p.routine.friend()))
                                .thenComparingDouble(other -> mob.distanceToSqr(other))
                                .thenComparing(TownspersonEntity::getUUID)).orElse(null);
                if (neighbour == null) return false;
                at = neighbour.blockPosition();
                peer = neighbour.getUUID();
            }
        }
        return at != null && level.hasChunkAt(at);
    }

    @Override public boolean tick() {
        var level = (ServerLevel) mob.level();
        var data = SettlementData.get(level.getServer());
        var t = data.town(town).orElse(null);
        if (t == null || t.settlement.day != day || !CommonsRoles.workPhase(level, mob)) return false;
        var s = t.settlement;
        var p = free(s, mob.getUUID());
        if (p == null || WorkerDay.choice(p, day) != reason) return false;
        Townsperson other = null;
        if (peer != null) {
            if (mob instanceof TownspersonEntity self && self.chatting().on()) return false;
            if (!(level.getEntity(peer) instanceof TownspersonEntity e) || !available(s, e)) return false;
            at = e.blockPosition();
            other = free(s, peer);
        }
        if (!level.hasChunkAt(at)) return false;
        if (!walk(at, 2.0)) {
            linger = 0;
            return !lost();
        }
        mob.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
        if (++linger < (reason == Break.REST ? 80 : 40)) return true;
        if (reason == Break.BITE) {
            // Re-read this public bin after the walk. A competing eater, moved stock or a new private lock wins.
            var meal = CoreStores.takePublic(level, at, 0, CampInvitations::plainMeal, 1, false);
            if (meal.isEmpty()) return false;
            level.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.6f, 1f);
        }
        var tie = other == null ? WorkerContacts.Tie.NEIGHBOUR : WorkerContacts.of(s, p).tie(other.id);
        String skill = other == null || p.profession == null ? "" : CommonsRoles.workSkill(p.profession, "");
        if (WorkerDay.finish(p, day, reason, other, tie, skill)) data.setDirty();
        return false;
    }

    @Override public void stop() {
        super.stop();
        next = mob.level().getGameTime() + RETRY;
        reason = Break.NONE;
        peer = null;
        at = null;
    }

    @Override public Task task() {
        return switch (reason) {
            case BITE -> Task.EATING;
            case COMPANY -> Task.CHATTING;
            case REST -> Task.RESTING;
            case NONE -> Task.IDLE;
        };
    }
}
