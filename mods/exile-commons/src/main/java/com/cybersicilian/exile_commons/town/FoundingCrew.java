package com.cybersicilian.exile_commons.town;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The people who answered a town's first invitations. Keep their names even after death or departure.
 * A spare bed can be offered again, an invitation cannot. The job book always has first pick of the crew.
 */
public final class FoundingCrew {
    private static final Set<String> STARTING_POSTS = Set.of("builder", "farmer", "woodcutter", "miner");
    public static final int LIMIT = 4;
    public static final int MEALS = 2;
    private final Set<UUID> arrivals = new LinkedHashSet<>();
    private boolean active, directed, homestead, recruiting, scouting;
    private long revision;

    public int remaining(int population) {
        return Math.max(0, LIMIT - Math.max(arrivals.size(), population));
    }

    /** Distant post keepers can be on the first town's books before anyone lives here. */
    public int remaining(Settlement town) {
        return remaining((int) town.people.stream().filter(p -> p.post == null).count());
    }

    /** An open bunk is still needed by a local sleeper moving in from camp. Leave the POI free for that move. */
    public int vacancies(Settlement town, int open) {
        if (open <= 0 || arrivals.isEmpty()) return Math.max(0, open);
        int left = open;
        for (Townsperson p : town.people) {
            if (p.post == null && !p.housed && arrivals.contains(p.id) && --left == 0) break;
        }
        return left;
    }

    public boolean directed() { return directed; }

    /** Directing new construction is independent of recalling the spare hands. */
    public boolean direct(boolean enabled, long expected) {
        if (revision != expected || directed == enabled) return false;
        directed = enabled;
        revision++;
        return true;
    }

    public boolean active() { return active; }
    public long revision() { return revision; }
    public Set<UUID> arrivals() { return java.util.Collections.unmodifiableSet(arrivals); }
    public boolean holds(UUID id) { return active && arrivals.contains(id); }

    /**
     * Keep only the invited hands still needed for explicit town orders out of the automatic watch.
     * Count others already holding a post first. Prefer the current trade, then a spare hand, and only
     * then recall a founding hand already on automatic duty. A promised room can still be under construction.
     */
    public Set<UUID> reserved(Settlement town) {
        var jobs = town.jobs;
        if (!active || arrivals.isEmpty() || jobs.isEmpty()) return Set.of();
        var reserved = new LinkedHashSet<UUID>();
        var open = new HashMap<>(jobs.posts());
        var free = new ArrayList<Townsperson>(LIMIT);
        for (var p : town.people) {
            boolean eligible = holds(p.id) && p.post == null && !p.keepsRole() && !p.employed()
                    && !p.isChild(town.day) && !Absences.away(town, p);
            var pin = jobs.pin(p.id);
            if (eligible && pin.isEmpty()) free.add(p);
            else {
                if (eligible) reserved.add(p.id);
                open.computeIfPresent(eligible ? pin.orElseThrow() : p.profession, (k, n) -> n == 1 ? null : n - 1);
            }
        }
        for (var p : free) {
            if (!open.containsKey(p.profession)) continue;
            reserved.add(p.id);
            open.computeIfPresent(p.profession, (k, n) -> n == 1 ? null : n - 1);
        }
        int need = open.values().stream().mapToInt(Integer::intValue).sum();
        free.sort(java.util.Comparator.comparing(p -> Duties.is(p.profession)));
        for (var p : free) {
            if (need <= 0) break;
            if (reserved.add(p.id)) need--;
        }
        return Set.copyOf(reserved);
    }

    public boolean setActive(boolean enabled, long expected) {
        if (revision != expected || enabled == active) return false;
        active = enabled;
        revision++;
        return true;
    }

    public boolean homestead() { return homestead; }
    public boolean recruiting() { return recruiting; }

    /** Only an unfounded workforce can take the one bedless place. Departures never reset the invitation list. */
    public boolean emptyCamp(Settlement town) {
        return town.crew == this && !homestead && arrivals.isEmpty() && remaining(town) == LIMIT && !Settlement.SHUT.test(town);
    }

    public boolean pioneer(Settlement town, UUID id, long expected) {
        if (!emptyCamp(town) || expected != revision || town.person(id).isPresent()) return false;
        directed = homestead = recruiting = scouting = true;
        // Set floors, never assign professions. Staffing still needs the real rooms and eligible adults.
        // A custom order, including a closed task, takes precedence. Never repeat this on a later arrival.
        if (town.jobs.isEmpty()) STARTING_POSTS.forEach(trade -> town.jobs.posts(trade, 1));
        enroll(town, id, null);
        return true;
    }

    /** Pausing arrivals keeps the pioneer working. Recalling the entire crew suspends both. */
    public boolean recruit(Settlement town, boolean enabled, long expected) {
        if (town.crew != this || revision != expected || !homestead || recruiting == enabled
                || enabled && (remaining(town) == 0 || Settlement.SHUT.test(town))) return false;
        recruiting = enabled;
        revision++;
        return true;
    }

    public boolean scouting() { return scouting; }

    public boolean scout(Settlement town, boolean enabled, long expected) {
        if (town.crew != this || revision != expected || !homestead || scouting == enabled
                || enabled && Settlement.SHUT.test(town)) return false;
        scouting = enabled;
        revision++;
        return true;
    }

    public int places(Settlement town) {
        return town.crew == this && recruiting && active && !Settlement.SHUT.test(town) ? remaining(town) : 0;
    }

    /** Call with a new id only after claiming the bed. No fictional bedroom or inventory credit. */
    public boolean admit(Settlement town, UUID id, long bed, long expected) {
        if (town.crew != this || expected != revision || remaining(town) == 0 || Settlement.SHUT.test(town)
                || town.person(id).isPresent() || arrivals.contains(id)
                || town.people.stream().anyMatch(p -> p.bed != null && p.bed == bed)) return false;
        enroll(town, id, bed);
        return true;
    }

    private void enroll(Settlement town, UUID id, Long bed) {
        Townsperson person = new Townsperson(id, null);
        person.skills.prepare(person.skillXp);
        person.spawnPending = true;
        person.bed = bed;
        person.housed = false;
        person.homeValue = 0;
        if (!homestead && arrivals.isEmpty() && !town.jobs.closed("builder") && town.jobs.posts("builder") == 0)
            town.jobs.posts("builder", 1);
        town.people.add(person);
        arrivals.add(id);
        active = true;
        if (arrivals.size() == LIMIT) recruiting = false;
        revision++;
    }

    void restore(boolean enabled, boolean manual, long saved, java.util.List<UUID> people,
                 boolean started, boolean open, boolean search) {
        arrivals.clear();
        people.stream().limit(LIMIT).forEach(arrivals::add);
        revision = Math.max(arrivals.size(), saved);
        active = enabled;
        directed = manual;
        homestead = started && !arrivals.isEmpty();
        recruiting = homestead && open && arrivals.size() < LIMIT;
        scouting = homestead && search;
    }
}
