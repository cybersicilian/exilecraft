package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.WorkerContacts;
import java.util.HashMap;
import java.util.UUID;

/** The same public thought as the Census Board. Never use player-specific confessions or create missing people. */
final class FolkContacts {
    private FolkContacts() {}

    /** Introduce four actual housemates. Keep every existing bond, including a rivalry or an apprenticeship. */
    static boolean introduce(net.minecraft.server.MinecraftServer server, Settlement town, java.util.List<UUID> ids, boolean commit) {
        if (ids.size() != 4 || new java.util.HashSet<>(ids).size() != 4) return false;
        var data = FolkData.get(server);
        var tenants = ids.stream().map(data.folk::get).toList();
        for (Folk f : tenants) if (f == null || !town.id.equals(f.town) || town.person(f.id).isEmpty()) return false;
        if (commit && befriend(tenants, town.day)) data.setDirty();
        return true;
    }

    static boolean befriend(java.util.List<Folk> tenants, long day) {
        boolean changed = false;
        for (int i = 0; i < tenants.size(); i++) for (int j = i + 1; j < tenants.size(); j++) {
            Folk a = tenants.get(i), b = tenants.get(j);
            if (a.ties.containsKey(b.id) || b.ties.containsKey(a.id)) continue;
            FolkRules.tie(a, b, Tie.Kind.FRIEND, Tie.Kind.FRIEND, day, "home");
            changed = true;
        }
        return changed;
    }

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
