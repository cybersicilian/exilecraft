package com.cybersicilian.exile_core.compat;

/**
 * Percussive Maintenance's Jiggle the Handle (#1280): Create's kinetic block entities take this through
 * {@code mixin.compat.create.KineticStressMixin}, so a thump can clear the flicker tally Create pops a machine for
 * (past 128, from speed changing too often).
 */
public interface FlickerSettle {
    void exile$settleFlicker();
}
