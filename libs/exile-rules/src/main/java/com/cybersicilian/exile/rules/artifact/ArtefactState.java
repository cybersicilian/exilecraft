package com.cybersicilian.exile.rules.artifact;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Where one Artefact stands on a server (Ian, 2026-12-06: "once a unique weapon is created, nobody else can have it";
 * docs/progression/balance.md § Content to fill the road). An Artefact is unmade until its source makes it (a craft,
 * a find, a sale), then held: one stack in the world carries its token, and any stack with another token is a copy.
 * Destroyed or lost, it waits {@link #RETURN_TICKS} and goes back to its source, unmade, so the road never has a hole.
 * Plain data; the runtime ledger keeps one of these per Artefact id.
 *
 * @param phase   unmade, held or lost
 * @param token   the genuine stack's token while held (null otherwise)
 * @param lostAt  the game time it was lost, while lost
 * @param holders the characters or players who have held it in this life, oldest first (at most {@link #HOLDERS_KEPT})
 */
public record ArtefactState(Phase phase, UUID token, long lostAt, List<UUID> holders) {
    public enum Phase { UNMADE, HELD, LOST }

    /** Seven in-game days before a lost Artefact can be made, found or bought again. */
    public static final long RETURN_TICKS = 7L * 24_000L;
    /** Holders remembered per life. */
    public static final int HOLDERS_KEPT = 16;

    public static final ArtefactState UNMADE = new ArtefactState(Phase.UNMADE, null, 0L, List.of());

    public ArtefactState {
        Objects.requireNonNull(phase);
        holders = List.copyOf(holders);
        if (phase == Phase.HELD) Objects.requireNonNull(token, "a held Artefact has a token");
    }

    /** Whether its source may make it now. */
    public boolean claimable() {
        return phase == Phase.UNMADE;
    }

    /** Whether a stack with this token is the one genuine copy. */
    public boolean genuine(UUID stackToken) {
        return phase == Phase.HELD && token.equals(stackToken);
    }

    /** Made: a new life with this token, held by {@code holder} if known. Only an unmade Artefact can be claimed. */
    public ArtefactState claim(UUID newToken, UUID holder) {
        if (!claimable()) throw new IllegalStateException("already " + phase);
        return new ArtefactState(Phase.HELD, newToken, 0L, holder == null ? List.of() : List.of(holder));
    }

    /** Seen held by {@code holder}: added to the holders when they aren't the last one. */
    public ArtefactState heldBy(UUID holder) {
        if (phase != Phase.HELD || holder == null || (!holders.isEmpty() && holders.getLast().equals(holder))) return this;
        List<UUID> next = new ArrayList<>(holders);
        next.add(holder);
        while (next.size() > HOLDERS_KEPT) next.removeFirst();
        return new ArtefactState(phase, token, 0L, next);
    }

    /** Destroyed or lost at {@code now}: only a held Artefact can be lost; its holders stay on record. */
    public ArtefactState lose(long now) {
        return phase == Phase.HELD ? new ArtefactState(Phase.LOST, null, now, holders) : this;
    }

    /** Back to its source, unmade, once lost for {@link #RETURN_TICKS}. */
    public ArtefactState settle(long now) {
        return phase == Phase.LOST && now - lostAt >= RETURN_TICKS ? UNMADE : this;
    }
}
