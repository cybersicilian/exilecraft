package com.cybersicilian.exile_commons.world;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * A townsperson stopped to talk to another (#1903): they stand still and face each other for a few seconds while the
 * lines are said. Whoever starts the talk (Exile Legends' folk glue) picks the pair and the lines; this only holds
 * them there. Priority 2 with MOVE and LOOK: the day's walking ({@link FolkDay}'s restriction, the stroll) waits for
 * it, and anything at priority 1 (fleeing, a fight, a showing, the watch) cuts it short. It ends by itself when its
 * time is up, when either of them falls asleep or takes a target, or when the other walks off or is gone.
 */
public final class Chatting extends Goal {
    /** How far apart two can stand and still be talking. */
    public static final double REACH = 4;

    private final TownspersonEntity person;
    @Nullable private TownspersonEntity with;
    private long until;

    Chatting(TownspersonEntity person) {
        this.person = person;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Stops to talk to {@code other} for {@code ticks}. */
    public void begin(TownspersonEntity other, int ticks) {
        if (person.heldFrom(null) || other.heldFrom(null)) return;
        with = other;
        until = person.level().getGameTime() + ticks;
    }

    public void end() {
        with = null;
    }

    /** Talking to someone now. */
    public boolean on() {
        return with != null;
    }

    @Nullable
    public TownspersonEntity with() {
        return with;
    }

    @Override
    public boolean canUse() {
        if (with != null && !holds(with)) end();
        return with != null;
    }

    private boolean holds(TownspersonEntity other) {
        return !person.heldFrom(null) && !other.heldFrom(null) && person.level().getGameTime() < until && other.isAlive() && !other.isRemoved() && !person.isSleeping()
                && !other.isSleeping() && person.getTarget() == null && person.distanceToSqr(other) <= (REACH + 1) * (REACH + 1);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        person.getNavigation().stop();
    }

    @Override
    public void tick() {
        TownspersonEntity other = with;
        if (other == null) return;
        person.getNavigation().stop();   // the day's errands (a hall, a barrow) never walk them off mid-word
        person.getLookControl().setLookAt(other, 30.0F, 30.0F);
    }

    @Override
    public void stop() {
        end();   // cut short by something more urgent: the talk is over, not resumed
    }
}
