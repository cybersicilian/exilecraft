package com.cybersicilian.exile_legends.storied;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What a tool, weapon or piece of armour has been through (Living world tab, idea 2): who made it and when, the
 * notable things it brought down, who has carried it, and the name it earned. No Minecraft types; the item glue
 * keeps it in the {@code exile_legends:story} data component. Nothing here changes how the item works: a story is
 * told, never counted into a stat.
 *
 * @param makerId      the maker's UUID, or null when nobody skilled enough made it (found, looted, or crafted green)
 * @param madeDay      the Chronicle day it was made, or -1
 * @param deeds        the most recent notable kills, oldest first, at most {@link #MAX_DEEDS}
 * @param notableKills every notable kill ever, kept even after old deeds drop off the list
 * @param wielders     who has carried it, first first, at most {@link #MAX_WIELDERS}
 * @param earnedName   the name its deeds gave it, or "" until it has earned one
 */
public record Story(UUID makerId, String makerName, long madeDay, List<Deed> deeds, int notableKills,
                    List<Wielder> wielders, String earnedName) {
    public static final int MAX_DEEDS = 12;
    public static final int MAX_WIELDERS = 8;
    /** Notable kills before an item earns a name. */
    public static final int NAME_AFTER = 3;

    public static final Story EMPTY = new Story(null, "", -1, List.of(), 0, List.of(), "");

    /** One notable kill: what fell (entity type id and the name it had), on what day, and whether it was a boss. */
    public record Deed(String target, String name, long day, boolean boss) {
    }

    public record Wielder(UUID id, String name) {
    }

    public Story {
        makerName = makerName == null ? "" : makerName;
        earnedName = earnedName == null ? "" : earnedName;
        deeds = List.copyOf(deeds);
        wielders = List.copyOf(wielders);
    }

    public boolean hasMaker() {
        return makerId != null;
    }

    public boolean isEmpty() {
        return equals(EMPTY);
    }

    /** Stamped once, when a skilled hand makes it. */
    public Story made(UUID maker, String name, long day) {
        return new Story(maker, name, day, deeds, notableKills, wielders, earnedName);
    }

    /** Adds a notable kill; the oldest deed drops off once the list is full, but the count keeps going. */
    public Story withDeed(Deed deed) {
        List<Deed> next = new ArrayList<>(deeds);
        next.add(deed);
        while (next.size() > MAX_DEEDS) next.remove(0);
        return new Story(makerId, makerName, madeDay, next, notableKills + 1, wielders, earnedName);
    }

    /**
     * Notes a wielder. Returns this same instance when nothing changed, so callers can skip writing the component.
     * A known wielder who changed their name is renamed in place; past the cap, the oldest wielder is forgotten
     * (the first is kept: whoever first carried it is part of its story).
     */
    public Story withWielder(UUID id, String name) {
        List<Wielder> next = new ArrayList<>(wielders);
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i).id().equals(id)) {
                if (next.get(i).name().equals(name)) return this;
                next.set(i, new Wielder(id, name));
                return new Story(makerId, makerName, madeDay, deeds, notableKills, next, earnedName);
            }
        }
        next.add(new Wielder(id, name));
        while (next.size() > MAX_WIELDERS) next.remove(1);
        return new Story(makerId, makerName, madeDay, deeds, notableKills, next, earnedName);
    }

    /** True once it has done enough to be named and has no name yet. */
    public boolean readyToName() {
        return earnedName.isEmpty() && notableKills >= NAME_AFTER;
    }

    public Story named(String name) {
        return new Story(makerId, makerName, madeDay, deeds, notableKills, wielders, name);
    }

    /** The last {@code n} deeds, newest first (what a tooltip shows). */
    public List<Deed> recentDeeds(int n) {
        List<Deed> out = new ArrayList<>();
        for (int i = deeds.size() - 1; i >= 0 && out.size() < n; i--) out.add(deeds.get(i));
        return out;
    }
}
