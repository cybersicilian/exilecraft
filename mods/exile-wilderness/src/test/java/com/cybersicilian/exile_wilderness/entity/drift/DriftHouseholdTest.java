package com.cybersicilian.exile_wilderness.entity.drift;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DriftHouseholdTest {
    @Test void unloadingNeverCreatesASecondResident() {
        UUID id = UUID.fromString("e9bba7ca-4010-40e4-9a1e-847d62b772d1");
        var newMember = new DriftHousehold.Member(id, false);
        var savedMember = new DriftHousehold.Member(id, true);
        assertEquals(DriftHousehold.Action.CREATE, DriftHousehold.reconcile(newMember, DriftHousehold.Presence.CONFIRMED_ABSENT));
        for (var member : new DriftHousehold.Member[] {newMember, savedMember}) {
            assertEquals(DriftHousehold.Action.WAIT, DriftHousehold.reconcile(member, DriftHousehold.Presence.UNLOADED_OR_UNKNOWN));
            assertEquals(DriftHousehold.Action.KEEP, DriftHousehold.reconcile(member, DriftHousehold.Presence.LOADED));
        }
        assertEquals(DriftHousehold.Action.WAIT, DriftHousehold.reconcile(savedMember, DriftHousehold.Presence.CONFIRMED_ABSENT));
    }
}
