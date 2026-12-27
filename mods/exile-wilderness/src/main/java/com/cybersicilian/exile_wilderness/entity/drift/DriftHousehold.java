package com.cybersicilian.exile_wilderness.entity.drift;

import java.util.UUID;

/** Household identity belongs to the house, never to its current world coordinate. */
public final class DriftHousehold {
    public enum Presence { LOADED, UNLOADED_OR_UNKNOWN, CONFIRMED_ABSENT }
    public enum Action { KEEP, WAIT, CREATE }
    public record Member(UUID id, boolean created) {
        public Member {
            if (id == null) throw new IllegalArgumentException("member id required");
        }
    }

    private DriftHousehold() {}

    /**
     * A previously created member is never recreated merely because it is not loaded. The owner must persist
     * the created flag and UUID with the house, and confirm absence across persisted entities before replacement.
     */
    public static Action reconcile(Member member, Presence presence) {
        if (member == null || presence == null) throw new IllegalArgumentException("member and presence required");
        if (presence == Presence.LOADED) return Action.KEEP;
        if (presence == Presence.UNLOADED_OR_UNKNOWN || member.created()) return Action.WAIT;
        return Action.CREATE;
    }
}
