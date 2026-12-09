package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.function.BiPredicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * A boss's passive (Ian, 2026-12-07: "bosses should have passive behavior as well"): something it does on its own,
 * every tick it stands, with no wind-up and no blow of its own: the Regent's slag footprints, the heat that scorches the
 * ground round it, the way it wades through a wall, the round it walks at rest. {@code docs/bosses/wreck-and-passives.md}
 * holds the rule (a passive is always shown, never a hidden tax) and every boss's.
 *
 * <p>A boss lists its passives once ({@link FrontierBoss#passives}); {@link Passives} runs them on the server each tick
 * it is not held, saves them with it and ends them with the fight. A passive narrows when it runs with {@link #when}
 * ({@link #resting()}, {@link #fighting()}, {@link #fromPhase}).</p>
 */
public interface Passive {
    /** Server, each tick it runs. */
    void tick(FrontierBoss boss, ServerLevel level, Stance stance);

    /** Server, as the fight ends: {@code won} when the boss fell, false for a wipe, a reset or a discard. */
    default void end(FrontierBoss boss, ServerLevel level, boolean won) {}

    default void save(CompoundTag tag) {}

    default void load(CompoundTag tag) {}

    /** This passive, running only while {@code test} holds. */
    default Passive when(BiPredicate<FrontierBoss, Stance> test) {
        Passive self = this;
        return new Passive() {
            @Override
            public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
                if (test.test(boss, stance)) self.tick(boss, level, stance);
            }

            @Override
            public void end(FrontierBoss boss, ServerLevel level, boolean won) {
                self.end(boss, level, won);
            }

            @Override
            public void save(CompoundTag tag) {
                self.save(tag);
            }

            @Override
            public void load(CompoundTag tag) {
                self.load(tag);
            }
        };
    }

    /** At rest only. */
    static BiPredicate<FrontierBoss, Stance> resting() {
        return (boss, stance) -> stance == Stance.REST;
    }

    /** In the fight only. */
    static BiPredicate<FrontierBoss, Stance> fighting() {
        return (boss, stance) -> stance == Stance.FIGHT;
    }

    /** From phase {@code phase} on (the Regent's wake once its crust is shed). */
    static BiPredicate<FrontierBoss, Stance> fromPhase(int phase) {
        return (boss, stance) -> boss.phase() >= phase;
    }
}
