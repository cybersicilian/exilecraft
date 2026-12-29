package com.cybersicilian.exile.rules.body;

/** Water reserve in resting ticks. A full drink lasts half a day, less under exertion. */
public record Hydration(int water, long protectedUntil) {
    public static final int CAPACITY = 12000;
    public static final int DAY = 24000;
    public static final int LOW = 2000;
    public Hydration {
        water = Math.clamp(water, 0, CAPACITY);
    }
    public Hydration drink(long now, boolean camel) {
        return new Hydration(CAPACITY, camel ? now + DAY : 0);
    }
    public Hydration change(long now, boolean camel, int delta) {
        if (camel && now < protectedUntil)
            return this;
        return new Hydration(water + delta, 0);
    }
    public Hydration salt(long now, boolean camel, boolean dryMouth) {
        return dryMouth ? this : change(now, camel, -2000);
    }
}
