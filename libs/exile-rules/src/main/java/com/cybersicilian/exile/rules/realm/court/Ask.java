package com.cybersicilian.exile.rules.realm.court;

import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.step.Forecast;

import java.util.Locale;

/**
 * One matter before a ruling house's court this season (docs/realms.md R8, a court day): who asks, what they ask, and
 * the office that answers when players don't. Each carries the forecast it rests on, so a court day or the map table
 * draws it as icons and figures (the faction's strength against the liege's, a vassal's opinion term by term).
 */
public sealed interface Ask {
    Office office();

    /** Its name within the season: a {@link Council.Ruling} names it, and so does the deed it becomes. */
    String key();

    /** Vassals who share a grievance ask the house to cut their tithe. Granted, it falls by 30%; refused, they hold a
     * TAXED grudge and may revolt together. */
    record Demand(Forecast.Faction faction) implements Ask {
        public Office office() { return Office.STEWARD; }
        public String key() { return "demand:" + faction.liege().id().v(); }
    }

    /** A vassal at or below the revolt line, with the reasons. Two such seasons in a row and it may break away. */
    record Discontent(Forecast.Mood mood) implements Ask {
        public Office office() { return Office.STEWARD; }
        public String key() { return "discontent:" + mood.vassal().id().v(); }
    }

    /** A match for an heir of the house: a marriage brings an alliance and a claim each way, and ends grudges. */
    record Match(Forecast.Match match) implements Ask {
        public Office office() { return Office.CHANCELLOR; }
        public String key() { return "match:" + match.heir().id().v() + ":" + match.with().id().v(); }
    }

    /** A claim the house may press by war. */
    record Press(Forecast.Press press) implements Ask {
        public Office office() { return Office.MARSHAL; }
        public String key() { return "press:" + press.claim().on().v() + ":" + press.claim().kind().name().toLowerCase(Locale.ROOT); }
    }

    /**
     * A sign of a plot against the house (a friend's letter, a rumour, a watcher, a taster taken ill) and the first
     * season it may strike. It names neither the plotter nor the method: finding those out is play's.
     */
    record Warning(PlotId plot, Plot.Sign sign, int signTurn, int soonest) implements Ask {
        public Office office() { return Office.SPYMASTER; }
        public String key() { return "warning:" + plot.v(); }
    }
}
