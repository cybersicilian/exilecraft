package com.cybersicilian.exile.compat.flight;

/** One FlightLib equipment check, shared by its action and speed decisions on either side. */
public interface HoverContext {
    int LIMIT = 8;

    boolean exile$canUseBuilderPack();
    double exile$room();
    boolean exile$descending();

    /** Height above the physical surface, independent of the world's origin or the deck's storage coordinates. */
    static double remaining(double feet, double surface) {
        double height = feet - surface;
        return height >= -1e-5 && height < LIMIT ? LIMIT - Math.max(0, height) : 0;
    }

    /** Ease off before the last step. FlightLib applies the speed before vanilla drag and gravity. */
    static double speed(double configured, double room) {
        // Leave a fraction of a pixel so rounding cannot alternate between no support and full thrust.
        return Math.min(configured, Math.max(0, room - 1.0 / 1024) * 0.5);
    }
}
