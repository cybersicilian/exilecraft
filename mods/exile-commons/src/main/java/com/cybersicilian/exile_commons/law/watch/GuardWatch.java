package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.contraband.Contraband;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

/**
 * One guard's eye on the players around them (docs/crime/watch.md). About once a second it looks over the players in
 * its town and, by {@link WatchRules#response}, shadows a suspect, walks up to stop a wanted player ({@link Challenge}),
 * or shouts and turns on an outlaw or someone who resisted. Every {@link TownspersonEntity} makes one and hands it its
 * goals and AI step; it does nothing while the person isn't a guard.
 */
public final class GuardWatch {
    /** What the guard is doing about its quarry. HOLD: a stop is open and the guard stands facing them. */
    enum Mode { NONE, SHADOW, APPROACH, HOLD, ESCORT, SEARCH }
    private net.minecraft.core.BlockPos destination;
    private UUID subject;
    private UUID distracted;
    private long forgetUntil;

    /** Lines a guard says on starting to shadow someone ({@code exile_commons.watch.suspect.<n>}). */
    static final int SUSPECT_LINES = 3;
    /** Ticks between re-reading which town the guard belongs to. */
    private static final int TOWN_TICKS = 200;
    /** A guard keeps fighting a player who struck it this long, hunted or not. */
    private static final int STRUCK_TICKS = 200;
    private static final double SHADOW_SPEED = 0.6, APPROACH_SPEED = 0.8;

    private final TownspersonEntity guard;
    private Mode mode = Mode.NONE;
    @Nullable private ServerPlayer quarry;
    private long until;
    /** An outlaw this guard shouted at, struck when the shout's moment is up. */
    @Nullable private ServerPlayer striking;
    private long strikeAt;
    /** When this guard last shadowed each character, for the cooldown. */
    private final Map<UUID, Long> shadowed = new HashMap<>();
    @Nullable private SettlementData.Town town;
    private long townAt = -1;

    public GuardWatch(TownspersonEntity guard) {
        this.guard = guard;
    }

    /** Shadowing, walking up and standing for a stop: MOVE and LOOK, at the person's fighting priority. */
    public Goal goal() {
        return new Follow();
    }

    /** Fights the players its town hunts, on sight. */
    public Goal hunt() {
        return new NearestAttackableTargetGoal<>(guard, Player.class, 10, true, false,
                e -> e instanceof ServerPlayer p && hunts(p));
    }

    private UUID reported;
    private long reportUntil;

    /** A tip never diverts a guard from an arrest, an escort, paid service or a fight. */
    public boolean available(ServerPlayer informant, UUID townId) {
        if (mode != Mode.NONE || striking != null || !guard.isGuard() || !guard.isAlive() || guard.isSleeping()
                || guard.getTarget() != null || guard.isPassenger() || !present(informant)
                || !(guard.level() instanceof ServerLevel level)) return false;
        var who = Characters.id(informant);
        return !Challenge.underway(who) && !Jail.serving(level,who) && !Watch.hunted(townId,who,level.getGameTime())
                && Law.standing(level,townId,who).band().ordinal() < Heat.Band.WANTED.ordinal();
    }

    public boolean intercept(net.minecraft.world.entity.Mob raider) {
        if (!guard.canAttack(raider) || guard.isAlliedTo(raider) || guard.distanceToSqr(raider) > 32 * 32
                || guard.home() == null || !raider.blockPosition().closerThan(guard.home(),TownspersonEntity.GUARD_RANGE)) return false;
        var path = guard.getNavigation().createPath(raider,1);
        if (path == null || !path.canReach()) return false;
        guard.setTarget(raider);
        if (guard.getTarget() != raider) return false;
        reported = raider.getUUID();
        reportUntil = guard.level().getGameTime() + 200;
        guard.getNavigation().moveTo(path,0.8);
        return true;
    }

    /** Only this target may draw the guard outside the usual twelve-block leash. */
    public boolean intercepting() {
        var target = guard.getTarget();
        return reported != null && target != null && target.isAlive() && reported.equals(target.getUUID())
                && guard.isGuard() && !guard.isSleeping() && guard.canAttack(target) && mode == Mode.NONE && guard.level().getGameTime() < reportUntil
                && guard.home() != null && target.blockPosition().closerThan(guard.home(),TownspersonEntity.GUARD_RANGE);
    }

    public boolean escort(ServerPlayer visitor,net.minecraft.core.BlockPos door) {
        if (!guard.isGuard() || !present(visitor) || guard.getTarget()!=null || mode==Mode.HOLD
                || quarry!=null && quarry!=visitor || !visitor.level().hasChunkAt(door)) return false;
        var state=visitor.level().getBlockState(door);
        if (!state.is(net.minecraft.tags.BlockTags.DOORS)
                || !state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) return false;
        var facing=state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        var side=com.cybersicilian.exile_core.lockpick.LockEvents.approach(visitor,door)
                .orElseGet(()->door.getBottomCenter().subtract(visitor.position()));
        if (side.x*facing.getStepX()+side.z*facing.getStepZ()<0) facing=facing.getOpposite();
        var exit=door.relative(facing);
        if (state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
                ==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) exit=exit.below();
        if (!visitor.level().hasChunkAt(exit)) return false;
        var route=guard.getNavigation().createPath(exit,1);
        if (route==null || !route.canReach()) return false;
        lead(visitor,exit,Mode.ESCORT,400);
        Cue.mark(visitor,exit);
        return true;
    }

    public void investigate(ServerPlayer suspect,net.minecraft.core.BlockPos place,long duration) {
        if (!guard.isGuard() || !present(suspect) || mode==Mode.HOLD || guard.getTarget()!=null && guard.getTarget()!=suspect
                || quarry!=null && quarry!=suspect) return;
        if (striking==suspect) striking=null;
        if (guard.getTarget()==suspect) guard.setTarget(null);
        lead(suspect,place,Mode.SEARCH,duration);
    }

    private void lead(ServerPlayer p,net.minecraft.core.BlockPos place,Mode activity,long duration) {
        end();
        mode=activity;
        subject=Characters.id(p);
        quarry=p;
        destination=place.immutable();
        until=guard.level().getGameTime()+duration;
    }

    public void forgetQuestion(ServerPlayer p) {
        if (quarry==p) end();
        distracted=Characters.id(p);
        forgetUntil=p.level().getGameTime()+200;
    }

    private boolean distracted(UUID who,long now) {
        return now<forgetUntil && who.equals(distracted);
    }

    /** The guard's AI step, every tick. */
    public void tick(ServerLevel level) {
        if (reported != null && !intercepting()) {
            var target = guard.getTarget();
            if (target != null && reported.equals(target.getUUID()) && !guard.isWithinRestriction(target.blockPosition())) {
                guard.setTarget(null);
                guard.getNavigation().stop();
            }
            reported = null;
        }
        if (!guard.isGuard() || guard.isSleeping()) {
            if (mode != Mode.NONE) end();
            return;
        }
        long now = level.getGameTime();
        if (striking != null && now >= strikeAt) {
            if (present(striking)) guard.setTarget(striking);
            striking = null;
        }
        int beat = guard.tickCount + guard.getId();
        if (beat % 10 != 0) return;
        SettlementData.Town t = town(level);
        if (t == null) {
            if (mode != Mode.NONE) end();
            return;
        }
        forgive();
        if (mode==Mode.ESCORT || mode==Mode.SEARCH) {
            if (now>=until || !present(quarry) || !Characters.is(quarry,subject)
                    || guard.getTarget()!=null || !level.hasChunkAt(destination)
                    || mode==Mode.ESCORT && quarry.blockPosition().equals(destination)) end();
            else return;
        }
        if (mode == Mode.HOLD) {
            hold(t, now);
            return;
        }
        if (mode == Mode.APPROACH && (now > until || !present(quarry))) {
            if (present(quarry)) Challenge.gaveUp(quarry, guard, t);
            end();
        }
        if (mode == Mode.SHADOW && (now > until || !present(quarry))) end();
        if (mode == Mode.NONE && guard.getTarget() == null && beat % 20 == 0) look(level, t, now);
    }

    /** The player right-clicked this guard: an open stop shows again, and a wanted player is stopped at once. */
    public boolean interact(ServerPlayer p) {
        if (!guard.isGuard() || guard.isSleeping() || !(guard.level() instanceof ServerLevel level)) return false;
        SettlementData.Town t = town(level);
        if (t == null) return false;
        UUID who = Characters.id(p), townId = t.settlement.id;
        if (distracted(who,level.getGameTime())) return false;
        if (Challenge.heldBy(who, guard.getUUID())) {
            hold(p);
            Challenge.open(p, guard, t);
            return true;
        }
        if (Challenge.underway(who) || Jail.serving(level, who) || Watch.looksAway(level, townId, guard.getUUID(), who)) return false;
        Standing s = Law.standing(level, townId, who);
        if (s.band().ordinal() < Heat.Band.WANTED.ordinal() && !Watch.hunted(townId, who, level.getGameTime())) return false;
        if (!Challenge.claim(who, guard.getUUID(), townId)) return false;
        Watch.unhunt(townId, who);   // walking up to a guard gives you up: the fight stops for the stop
        guard.setTarget(null);
        hold(p);
        Challenge.open(p, guard, t);
        return true;
    }

    /** A button of this guard's stop (or its Close); false when no stop of this guard's is open for the player. */
    public boolean choose(ServerPlayer p, String option) {
        if (!Challenge.heldBy(Characters.id(p), guard.getUUID()) || !(guard.level() instanceof ServerLevel level)) return false;
        SettlementData.Town t = town(level);
        if (t == null) {
            Challenge.drop(Characters.id(p));
            return false;
        }
        Challenge.choose(p, guard, t, option);
        return true;
    }

    /** Whether this guard fights {@code p} on sight: its town hunts them, and it neither looks away nor holds a stop. */
    boolean hunts(ServerPlayer p) {
        if (!guard.isGuard() || p.isCreative() || p.isSpectator() || !(guard.level() instanceof ServerLevel level)) return false;
        SettlementData.Town t = town(level);
        if (t == null) return false;
        UUID who = Characters.id(p);
        return Watch.hunted(t.settlement.id, who, level.getGameTime()) && !Challenge.underway(who)
                && !Watch.looksAway(level, t.settlement.id, guard.getUUID(), who);
    }

    private void hold(ServerPlayer p) {
        mode = Mode.HOLD;
        quarry = p;
        guard.getNavigation().stop();
    }

    /** A stop is open: check the player is still there and still wanted; walking off sends the guard after them. */
    private void hold(SettlementData.Town t, long now) {
        if (!present(quarry) || !Challenge.heldBy(Characters.id(quarry), guard.getUUID())) {
            mode = Mode.NONE;
            quarry = null;
            return;
        }
        switch (Challenge.check(quarry, guard, t)) {
            case CHASE -> {
                mode = Mode.APPROACH;
                until = now + WatchRules.APPROACH_TICKS;
            }
            case END -> {
                mode = Mode.NONE;
                quarry = null;
            }
            case STAY -> {}
        }
    }

    /** Looks over the players in town for the one who matters most, if the guard sees them. */
    private void look(ServerLevel level, SettlementData.Town t, long now) {
        UUID townId = t.settlement.id;
        ServerPlayer best = null;
        WatchRules.Response bestResponse = WatchRules.Response.NONE;
        double sight = WatchRules.SIGHT * WatchRules.SIGHT;
        for (ServerPlayer p : level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                && p.distanceToSqr(guard) <= sight)) {
            if (!t.contains(level, p.blockPosition())) continue;
            UUID who = Characters.id(p);
            if (distracted(who,now) || Challenge.underway(who) || Jail.serving(level, who) || Contraband.rumRun(p)) continue;   // Rum Run (#2645)
            boolean hunted = Watch.hunted(townId, who, now);
            Standing s = Law.standing(level, townId, who);
            if (s.band() == Heat.Band.CLEAN && !hunted) continue;
            WatchRules.Response r = WatchRules.response(s.band(), hunted, Watch.looksAway(level, townId, guard.getUUID(), who));
            if (r.ordinal() <= bestResponse.ordinal()) continue;
            if (!Watch.called(townId, who, now) && (com.cybersicilian.exile_core.skills.LieLowPerks.clinging(p)
                    || !ExileServices.sight().sees(guard, p))) continue;
            best = p;
            bestResponse = r;
        }
        if (best == null) return;
        UUID who = Characters.id(best);
        switch (bestResponse) {
            case ATTACK -> attack(townId, best, who, now);
            case CHALLENGE -> {
                if (Challenge.claim(who, guard.getUUID(), townId)) {
                    mode = Mode.APPROACH;
                    quarry = best;
                    until = now + WatchRules.APPROACH_TICKS;
                }
            }
            case SHADOW -> shadow(best, who, now);
            case NONE -> {}
        }
    }

    /** A hunted player is fought at once; an outlaw first hears the shout, and the blow comes a moment later. */
    private void attack(UUID townId, ServerPlayer p, UUID who, long now) {
        if (Watch.hunted(townId, who, now)) {
            Watch.spotted(townId, who, now);
            guard.setTarget(p);
            return;
        }
        if (Watch.shouted(townId, who, now)) return;   // another guard shouted; the hunt begins in a moment
        Cue.say(guard, Component.translatable("exile_commons.watch.outlaw"));
        Watch.hunt(townId, who, now + WatchRules.SHOUT_TICKS);
        striking = p;
        strikeAt = now + WatchRules.SHOUT_TICKS;
    }

    private void shadow(ServerPlayer p, UUID who, long now) {
        Long last = shadowed.get(who);
        if (last != null && now - last < WatchRules.SHADOW_COOLDOWN_TICKS) return;
        shadowed.put(who, now);
        mode = Mode.SHADOW;
        quarry = p;
        until = now + WatchRules.SHADOW_TICKS;
        Cue.say(guard, Component.translatable("exile_commons.watch.suspect." + (1 + guard.getRandom().nextInt(SUSPECT_LINES))));
        com.cybersicilian.exile_core.hints.ExileHints.fire(p, Watch.HINT, "suspect");
    }

    /** Lets go of a player it isn't hunting, once they stopped striking it (a paid fine, a stood-down watch). */
    private void forgive() {
        if (!(guard.getTarget() instanceof ServerPlayer p)) return;
        boolean struck = guard.getLastHurtByMob() == p && guard.tickCount - guard.getLastHurtByMobTimestamp() < STRUCK_TICKS;
        if (!struck && !hunts(p) && !(mode == Mode.HOLD && p == quarry)) guard.setTarget(null);
    }

    private void end() {
        if ((mode == Mode.APPROACH || mode == Mode.HOLD) && quarry != null) {
            Challenge.release(Characters.id(quarry), guard.getUUID());
        }
        mode = Mode.NONE;
        quarry = null;
        guard.getNavigation().stop();
    }

    private boolean present(@Nullable ServerPlayer p) {
        return p != null && p.isAlive() && !p.hasDisconnected() && p.level() == guard.level();
    }

    /** The guard's town, read again every {@link #TOWN_TICKS}. */
    @Nullable
    private SettlementData.Town town(ServerLevel level) {
        long now = level.getGameTime();
        if (townAt < 0 || now < townAt || now - townAt >= TOWN_TICKS) {
            town = Watch.townOf(level, guard).orElse(null);
            townAt = now;
        }
        return town;
    }

    /** Shadowing from a few blocks off, walking up for a stop, and standing still while it is open. */
    private final class Follow extends Goal {
        Follow() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mode != Mode.NONE && present(quarry) && guard.getTarget() == null && guard.isGuard();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            guard.getNavigation().stop();
        }

        @Override
        public void tick() {
            ServerPlayer q = quarry;
            if (q == null) return;
            guard.getLookControl().setLookAt(q, 30F, 30F);
            double d = guard.distanceTo(q);
            boolean repath = guard.getNavigation().isDone() || guard.tickCount % 10 == 0;
            switch (mode) {
                case SHADOW -> {
                    if (d > WatchRules.SHADOW_DISTANCE + 2) {
                        if (repath) guard.getNavigation().moveTo(q, SHADOW_SPEED);
                    } else if (d < WatchRules.SHADOW_DISTANCE - 2) {
                        guard.getNavigation().stop();
                    }
                }
                case APPROACH -> {
                    if (d <= WatchRules.STOP_DISTANCE && guard.level() instanceof ServerLevel level) {
                        SettlementData.Town t = town(level);
                        if (t == null) {
                            end();
                            return;
                        }
                        hold(q);
                        Challenge.open(q, guard, t);
                    } else if (repath) {
                        guard.getNavigation().moveTo(q, APPROACH_SPEED);
                    }
                }
                case SEARCH, ESCORT -> {
                    if (mode==Mode.ESCORT && d>5) {
                        if (repath) guard.getNavigation().moveTo(q,SHADOW_SPEED);
                    } else if (destination.distToCenterSqr(guard.position())>2.25) {
                        if (repath) guard.getNavigation().moveTo(destination.getX()+.5,destination.getY(),destination.getZ()+.5,APPROACH_SPEED);
                    } else {
                        guard.getNavigation().stop();
                        if (mode==Mode.SEARCH) guard.getLookControl().setLookAt(destination.getX()+.5,destination.getY(),destination.getZ()+.5);
                    }
                }
                case HOLD -> guard.getNavigation().stop();
                case NONE -> {}
            }
        }
    }
}
