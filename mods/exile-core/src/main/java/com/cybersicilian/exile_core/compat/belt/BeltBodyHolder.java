package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.belt.BeltBody;

/**
 * A Create belt segment's body (#2392), kept by {@code mixin/compat/create/BeltBodyMixin} on every segment, saved and
 * sent to clients with the belt's own data, so both sides clamp its speed alike. A belt never fitted is
 * {@link BeltBody#KELP}, Create's belt as it comes.
 */
public interface BeltBodyHolder {
    BeltBody exile$body();

    void exile$setBody(BeltBody body);
}
