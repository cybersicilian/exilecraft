package com.cybersicilian.exile_commons.town;

/** Construction standard chosen once, when work reaches the first loaded stretch of a surveyed land road. */
public enum RoadGrade {
    GRAVEL, PAVED, FLAGSTONE;

    /** Each end contributes public surplus. The less secure end limits how safely crews can work. */
    public static RoadGrade choose(double richesA, double richesB, double safetyA, double safetyB,
                                   double terrain, boolean pass, boolean trunk, boolean capital, boolean feared) {
        double wealth = Math.max(0, richesA) + Math.max(0, richesB);
        int means = wealth >= 20_000 ? 3 : wealth >= 2_000 ? 2 : wealth >= 500 ? 1 : 0;
        int priority = (trunk ? 1 : 0) + (capital ? 1 : 0);
        int ground = (terrain >= 1.5 ? 1 : 0) + (pass || terrain >= 2.0 ? 1 : 0);
        double safety = Math.min(safetyA, safetyB);
        int danger = safety < 30 ? 2 : safety < 45 ? 1 : safety >= 65 ? -1 : 0;
        int score = means + priority - ground - danger - (feared ? 1 : 0);
        return score >= 4 ? FLAGSTONE : score >= 2 ? PAVED : GRAVEL;
    }

    /** Old saves have uniform town paving. Keep it on every road already started, including unfinished stretches. */
    public static RoadGrade saved(String name, boolean paved) {
        for (RoadGrade grade : values()) if (grade.name().equals(name)) return grade;
        return paved ? PAVED : null;
    }
}
