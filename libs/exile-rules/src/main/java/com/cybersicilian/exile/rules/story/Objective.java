package com.cybersicilian.exile.rules.story;

import java.util.Optional;

/**
 * One thing to do, as a typed condition the server can test (Legends tracks it, #1660). {@code target} is who or what
 * the verb acts on ({@link Verb#target()} says which kind), {@code at} the land it happens in (the atlas pin),
 * {@code with} what a {@link Verb#DELIVER} or {@link Verb#ESCORT} moves when it is in the ledger (the heirloom, the
 * claimant), and {@code carry} what kind of thing that is.
 */
public record Objective(Verb verb, Ref target, Optional<Ref.LandRef> at, Optional<Ref> with, Carry carry) {
    public enum Carry { NONE, HEIRLOOM, PERSON, PETITION, ENVOY_OFFER, WEREGILD, RELIEF, LEVY, PROOF, WARNING }

    public static Objective of(Verb verb, Ref target, Optional<Ref.LandRef> at) {
        return new Objective(verb, target, at, Optional.empty(), Carry.NONE);
    }

    public Objective carrying(Carry c) {
        return new Objective(verb, target, at, with, c);
    }

    public Objective carrying(Carry c, Ref what) {
        return new Objective(verb, target, at, Optional.of(what), c);
    }
}
