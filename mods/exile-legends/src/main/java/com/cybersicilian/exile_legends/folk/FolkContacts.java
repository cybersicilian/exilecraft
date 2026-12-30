package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.WorkerContacts;
import java.util.HashMap;
import java.util.UUID;

/** The same public thought as the Census Board. Never use player-specific confessions or create missing people. */
final class FolkContacts {
    private FolkContacts() {}

    static WorkerContacts read(Settlement s, Townsperson p) {
        return Towns.server().map(server -> view(s, p, FolkData.get(server).folk.get(p.id), Towns.day(server)))
                .orElse(WorkerContacts.NONE);
    }

    static WorkerContacts view(Settlement s, Townsperson p, Folk f, long day) {
        if (f == null || !p.id.equals(f.id) || !s.id.equals(f.town)) return WorkerContacts.NONE;
        var ties = new HashMap<UUID, WorkerContacts.Tie>();
        for (var tie : f.ties.values()) ties.put(tie.other(), switch (tie.kind()) {
            case RIVAL -> WorkerContacts.Tie.RIVAL;
            case COUPLE -> WorkerContacts.Tie.COUPLE;
            case FRIEND -> WorkerContacts.Tie.FRIEND;
            case APPRENTICE -> WorkerContacts.Tie.APPRENTICE;
            case MENTOR -> WorkerContacts.Tie.MENTOR;
        });
        var thought = FolkRules.onMind(f, p.needs, day);
        return new WorkerContacts(ties, "exile_legends.thought." + thought.key(), thought.detail(),
                f.looming != null || f.breaking != null || f.sulking(day));
    }
}
