package com.cybersicilian.exile.rules;

/** Moisture-sensitive processes use the same bands as the room panel. */
public final class IndoorClimate {
    public static final String STOVE = "sauna_stove";
    public static final String HEATED = "sauna_heated";
    public static final String STEAM = "sauna_steam";

    private IndoorClimate() {}

    public static double cureRate(CampRules.Weather air, boolean enclosed) {
        return enclosed && !air.skyOpen() ? CampRules.dryingRate(air, true) : 0;
    }

    public enum Session {
        COLD(0), HEAT(30), STEAM(15);

        public final int seconds;
        Session(int seconds) { this.seconds = seconds; }

        /** A change of room or treatment starts a new uninterrupted session. */
        public int advance(int elapsed, boolean same) {
            if (this == COLD) return 0;
            return same ? Math.min(seconds, elapsed + 1) : 0;
        }
    }

    public static Session sauna(boolean enclosed, boolean seat, boolean heated, boolean steaming, RoomClimate.Reading air) {
        if (!enclosed || !seat || !heated || air.warmth() != RoomClimate.Warmth.HOT) return Session.COLD;
        return steaming && air.wetness() == RoomClimate.Wetness.DAMP ? Session.STEAM : Session.HEAT;
    }
}
