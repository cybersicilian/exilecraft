package com.cybersicilian.exile.rules.sim;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * The contract this game speaks with its database (docs/spacetime.md § The contract; the rules crate's
 * {@code simcore::contract}, published as the {@code sim_contract} row). Every link says it once when it links, with
 * {@code speak}, and stands its system down with the database's reason when refused, instead of failing call by call.
 */
public final class SimContract {
    /** The contract this game was built for: the rules crate's {@code CONTRACT} when it was. */
    public static final int SPOKEN = 3;
    /** How the database's refusal ends when it is the older of the two ({@code simcore::contract::speak}). */
    public static final String OLD_DATABASE = "update the database";

    private SimContract() {
    }

    /**
     * Says the game's contract. Empty when the database serves it; else why not, with what to update. A database with no
     * {@code speak} (a contract-1 module not yet published again) counts as contract 1, and is served.
     *
     * @throws IOException when the answer was lost: say it again on the next link
     */
    public static Optional<String> speak(SimWire wire) throws IOException {
        SimWire.Answer a = wire.call("speak", List.of(SPOKEN));
        return a.done() || a.missing() ? Optional.empty() : Optional.of(a.refusal());
    }
}
