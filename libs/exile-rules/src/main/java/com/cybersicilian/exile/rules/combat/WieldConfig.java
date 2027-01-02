package com.cybersicilian.exile.rules.combat;

/** A handling penalty is always recoverable by giving the swing time to finish. */
public record WieldConfig(double slowPerLevel, double maxSlow) {
    public static final double LIMIT = 0.75;
    public static final WieldConfig DEFAULTS = new WieldConfig(0.025, 0.5);

    public WieldConfig {
        slowPerLevel = Double.isFinite(slowPerLevel) ? Math.max(0, slowPerLevel) : 0;
        maxSlow = Double.isFinite(maxSlow) ? Math.clamp(maxSlow, 0, LIMIT) : 0;
    }
}
