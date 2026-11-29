package com.cybersicilian.exile_legends.folk;

import java.util.UUID;

/** A tie from one townsperson to another. Each side holds its own end (a mentor's apprentice holds APPRENTICE). */
public record Tie(UUID other, Kind kind, long since) {
    public enum Kind {
        FRIEND(1.5), RIVAL(-2), COUPLE(4), MENTOR(1), APPRENTICE(1);

        /** Mood it adds while the other lives in the same town. */
        public final double mood;

        Kind(double mood) {
            this.mood = mood;
        }

        public String id() {
            return name().toLowerCase();
        }

        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return null;
        }
    }
}
