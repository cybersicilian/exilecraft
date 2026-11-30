package io.github.stainlessstasis.manifold.factory_component;

/**
 * A component the factory clock advances (docs/simulation-engine.md, "Performance"). One step code serves both
 * clocks: live, {@code dt} is 1 every tick; measured, {@code dt} is the ticks since the last step (20 by default).
 */
public interface Steppable {
    /** Advances {@code dt} ticks ending at {@code currentTick}, doing at most what {@code dt} live ticks would. */
    void step(long currentTick, int dt);

    /**
     * The ticks between this component's steps while it is measured, 0 while live. Input buffers stretch by one
     * window of the component's own throughput, so items handed over once per step never throttle a line.
     */
    default void setMeasuredWindow(int ticks) {}
}
