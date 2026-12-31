package com.cybersicilian.exile_core.compat.create;

import java.util.UUID;

/** Character who last saved this schedule on the server. Legacy and generated routes may have none. */
public interface ScheduleAuthor {
    UUID exile$writer();
    default boolean exile$milkRun() { return false; }
}
