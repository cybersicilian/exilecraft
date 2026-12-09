package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.annals.Event;
import java.util.List;
import net.minecraft.server.MinecraftServer;

/** The world's record of what happened, for the History skill. Exile Legends installs its Chronicle. */
public interface ChronicleAccess {
    ChronicleAccess NONE = new ChronicleAccess() {
        @Override
        public List<? extends Event> events(MinecraftServer server) { return List.of(); }

        @Override
        public String line(MinecraftServer server, Event event) { return ""; }
    };

    /** Several sources read as one: the events of each in turn, a line from whichever source holds the event. */
    static ChronicleAccess combine(List<ChronicleAccess> sources) {
        if (sources.size() == 1) return sources.get(0);
        return new ChronicleAccess() {
            @Override
            public List<? extends Event> events(MinecraftServer server) {
                List<Event> all = new java.util.ArrayList<>();
                for (ChronicleAccess s : sources) all.addAll(s.events(server));
                return all;
            }

            @Override
            public String line(MinecraftServer server, Event event) {
                for (ChronicleAccess s : sources) {
                    String line = s.line(server, event);
                    if (!line.isEmpty()) return line;
                }
                return "";
            }
        };
    }

    /** Every event on record, in the order it was recorded. */
    List<? extends Event> events(MinecraftServer server);

    /** The event written out: "On the 9th of Haying, year 62 of the Fall, ...". */
    String line(MinecraftServer server, Event event);
}
