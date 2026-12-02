package com.cybersicilian.exile.rules.story;

/**
 * What started a questline: Skyrim's Story Manager events in our terms. {@code event} is the ledger event the fact
 * cites (a grudge's cause, an heirloom's last move), -1 for facts laid down at genesis. The world kinds come from the
 * history; the player kinds are raised by Legends when undertakings run in play (#1660).
 */
public record Hook(Kind kind, long event, int turn) {
    public enum Kind {
        KIN_SLAIN, TOWN_SACKED, TOWN_IN_NEED, PACT_BROKEN, HEIR_DISPUTED, HARD_LIEGE, CLAIM, USURPED, WAR, HEIRLOOM_LOST,
        HEIRLOOM_TAKEN, PARENT_SLAIN, PLOT_AFOOT, MURDER_UNSOLVED, PLOT_FOUND,
        HOUSE_ENDED, HOUSE_RAISED, EPITHET, OFFER, TOWN_RUINED, BEAST_RAIDED,
        CRIME_REPORTED, ARTIFACT_PICKED_UP, SITE_ENTERED, RUMOUR_HEARD, COURT_DAY
    }
}
