package com.cybersicilian.exile.rules.sea.pit;

import java.util.Objects;
import java.util.UUID;

/** One player's attempt. Persist the bout id with its reward receipt before paying a winner. */
public record PitBout(UUID id, UUID fighter, int round, int rounds, Status status) {
    public enum Status { ACTIVE, DEFEATED, WON }

    public PitBout {
        Objects.requireNonNull(id);
        Objects.requireNonNull(fighter);
        Objects.requireNonNull(status);
        if (rounds < 1 || round < 0 || round > rounds
                || (status == Status.ACTIVE && round == rounds)
                || (status == Status.WON && round != rounds)) {
            throw new IllegalArgumentException("invalid bout state");
        }
    }

    public static PitBout start(UUID id, UUID fighter, int rounds) {
        return new PitBout(id, fighter, 0, rounds, Status.ACTIVE);
    }

    /** An opponent's defeat counts only for the registered fighter and the current round. */
    public PitBout opponentDefeated(UUID actor, int expectedRound) {
        if (status != Status.ACTIVE || !fighter.equals(actor) || expectedRound != round) return this;
        int next = round + 1;
        return new PitBout(id, fighter, next, rounds, next == rounds ? Status.WON : Status.ACTIVE);
    }

    /** Leaving, dying or failing the encounter abandons the attempt without an award. */
    public PitBout defeat() {
        return status == Status.ACTIVE ? new PitBout(id, fighter, round, rounds, Status.DEFEATED) : this;
    }
}
