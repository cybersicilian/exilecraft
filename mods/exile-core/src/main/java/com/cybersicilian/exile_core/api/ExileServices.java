package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.JudgeService;

/**
 * The live shared services every Exile mod uses, one instance each: the judge and stockpile access. Other mods call
 * these instead of defining their own interfaces (the one-mod rule, #49).
 */
public final class ExileServices {
    private static volatile JudgeService judge = JudgeService.NONE;
    private static volatile StockpileAccess stockpiles = StockpileAccess.NONE;
    private static volatile PollutionAccess pollution = PollutionAccess.NONE;

    private ExileServices() {}

    public static JudgeService judge() { return judge; }

    public static StockpileAccess stockpiles() { return stockpiles; }

    public static PollutionAccess pollution() { return pollution; }

    /** Set by Exile Core's pollution system (#16); null turns it back to {@link PollutionAccess#NONE}. */
    public static void installPollution(PollutionAccess p) {
        pollution = p == null ? PollutionAccess.NONE : p;
    }

    /** Sets the judge; null or {@link JudgeService#NONE} turns it off. Exile Core's JevSetup calls it on server start and stop (#62). */
    public static void installJudge(JudgeService j) {
        judge = j == null ? JudgeService.NONE : j;
    }

    /** Set by Exile Core when the server starts with a key (judge) and when stockpiles ship (#16). */
    public static void install(JudgeService j, StockpileAccess s) {
        if (j != null) judge = j;
        if (s != null) stockpiles = s;
    }
}
