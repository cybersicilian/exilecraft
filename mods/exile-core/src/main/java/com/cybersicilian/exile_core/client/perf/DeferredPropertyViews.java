package com.cybersicilian.exile_core.client.perf;

/** Installed only after all StateHolder map reads understand an unopened view. */
public interface DeferredPropertyViews {
    /** False for single-state definitions, construction and explicit map replacements. */
    boolean exile$stateView$direct();
}
