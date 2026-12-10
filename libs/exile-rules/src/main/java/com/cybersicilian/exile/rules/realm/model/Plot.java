package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;

import java.util.Optional;

/**
 * A figure's secret design on another house (realms.md R1b, docs/exile-ai.md § Events, #1697). A plot hatches from a
 * motive the ledger holds (a hot grudge, a claim on another's title, an heirloom the plotter's forebear made), and is a
 * murder, a theft, or the abduction of an heir to be raised as a ward in the plotter's house (#2315). It ripens
 * at {@code ripeTurn}, and strikes unless it is found first. A plot that struck and was never found stays in the
 * ledger as a <b>secret</b> while its plotter lives: an unsolved murder, a theft no one can prove.
 *
 * <p>A plot on a player's house (Ian, 2026-12-01: "anything, fairly warned") signs first: {@code sign} is set a
 * season ahead at least, and it never strikes before that season has passed. The realm never decides a strike on a
 * player; the play side stages it.
 *
 * @param house     the plotter's house
 * @param against   the house the plot strikes at
 * @param victim    who a murder is for (on a player's house, its ruler where the realm knows one), or the heir an
 *                  abduction takes
 * @param prize     what a theft takes
 * @param signTurn  the season the sign came (0: none yet)
 * @param struckTurn the season it struck (0: not yet)
 * @param cause     the fact behind the motive (the grudge's or claim's cause, the heirloom's making)
 */
public record Plot(PlotId id, Kind kind, Method method, Motive motive, PersonId plotter, HouseId house,
                   HouseId against, Optional<PersonId> victim, Optional<ArtifactId> prize, int startTurn,
                   int ripeTurn, Optional<Sign> sign, int signTurn, int struckTurn, Cause cause) {
    public enum Kind { MURDER, THEFT, ABDUCT }

    /** How it is done: blades on the road or at the gate, poison at a feast, a knife in the night, a thief's hand. */
    public enum Method { BLADES, POISON, KNIFE, HAND }

    public enum Motive { GRUDGE, CLAIM, HEIRLOOM }

    /** What warns a player: a friend's letter, a rumour, a stranger watching the house, a taster taken ill. */
    public enum Sign { WARNING_LETTER, RUMOUR, WATCHER, TASTER_ILL }

    /** How a plot comes to light: talk in the taverns, a letter taken, a hireling's confession, caught in the act. */
    public enum Exposure { RUMOUR, LETTER_TAKEN, CONFESSION, CAUGHT }

    public boolean struck() {
        return struckTurn > 0;
    }

    public boolean signed() {
        return sign.isPresent();
    }

    public Plot signed(Sign s, int turn) {
        return new Plot(id, kind, method, motive, plotter, house, against, victim, prize, startTurn, ripeTurn,
                Optional.of(s), turn, struckTurn, cause);
    }

    public Plot struck(int turn) {
        return new Plot(id, kind, method, motive, plotter, house, against, victim, prize, startTurn, ripeTurn, sign,
                signTurn, turn, cause);
    }

    /**
     * How a sign, followed up, brings its plot to light (the EXPOSE order, #2315): a friend's letter names the
     * hireling's letter, a rumour is traced, a watcher is caught, an ill taster's cook confesses.
     */
    public static Exposure exposedBy(Sign s) {
        return switch (s) {
            case WARNING_LETTER -> Exposure.LETTER_TAKEN;
            case RUMOUR -> Exposure.RUMOUR;
            case WATCHER -> Exposure.CAUGHT;
            case TASTER_ILL -> Exposure.CONFESSION;
        };
    }

    /** The sign that suits the method: poison shows in a taster, a knife in a watcher, blades in talk. */
    public static Sign signFor(Method m, boolean friendNear) {
        if (friendNear) return Sign.WARNING_LETTER;
        return switch (m) {
            case POISON -> Sign.TASTER_ILL;
            case KNIFE, HAND -> Sign.WATCHER;
            case BLADES -> Sign.RUMOUR;
        };
    }
}
