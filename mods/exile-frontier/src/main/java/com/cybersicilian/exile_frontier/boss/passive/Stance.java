package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;

/**
 * How a boss stands this tick, for its {@link Passive}s: resting with nobody to fight, or fighting. A boss held by its
 * reveal, a hit-stop or its death is neither, and its passives wait.
 */
public enum Stance {
    /** Nobody to fight: it keeps its ground, tends its hall, goes about its life. */
    REST,
    /** It has a target. */
    FIGHT;

    /** How {@code boss} stands now, or null while it is held (revealing, hit-stopped, dying). */
    public static Stance of(FrontierBoss boss) {
        if (boss.revealing() || boss.stopped() || boss.isDeadOrDying()) return null;
        return boss.getTarget() != null && boss.getTarget().isAlive() ? FIGHT : REST;
    }
}
