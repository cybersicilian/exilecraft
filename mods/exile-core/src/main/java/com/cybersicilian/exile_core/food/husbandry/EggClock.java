package com.cybersicilian.exile_core.food.husbandry;

/** A bird's own laying interval, shared between its ground drop and an Incubation nest. */
public interface EggClock {
    int exile$ticksToEgg();
    void exile$ticksToEgg(int ticks);

    /** Leave enough time to walk to the nest. A bird that misses it lays normally on the ground. */
    default boolean exile$nestDue() {
        return exile$ticksToEgg() <= 200;
    }
}
