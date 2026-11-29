package com.cybersicilian.exile_legends.calling;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One maker called by Resonance (Living world tab, idea 8): who, at which station, what they need and by when. The
 * maker is a townsperson or, rarely, a player. No Minecraft types; the station is a packed block position.
 */
public final class Calling {
    public static final int DEADLINE_DAYS = 7;

    public enum Status { OPEN, DONE, FAILED }

    /** One thing the maker needs: an item id or "#tag", how many, and how many have come. */
    public static final class Need {
        public final String what;
        public final int count;
        public final boolean rare;
        public int delivered;

        public Need(String what, int count, boolean rare) {
            this.what = what;
            this.count = count;
            this.rare = rare;
        }

        public int missing() {
            return Math.max(0, count - delivered);
        }

        public boolean met() {
            return delivered >= count;
        }
    }

    public final UUID id;
    /** The townsperson's id, or the player's. */
    public final UUID maker;
    public final boolean player;
    /** The maker's town (null for a player). */
    public final UUID town;
    public final String makerName;
    public final String skill;
    public final long startDay;
    public final List<Need> needs = new ArrayList<>();
    public Status status = Status.OPEN;
    /** The station the maker claimed, packed (BlockPos.asLong), and its dimension; a player claims one later. */
    public long station;
    public boolean hasStation;
    public String dimension = "minecraft:overworld";
    /** Players who brought something, for the Chronicle. */
    public final List<UUID> helpers = new ArrayList<>();

    public Calling(UUID id, UUID maker, boolean player, UUID town, String makerName, String skill, long startDay) {
        this.id = id;
        this.maker = maker;
        this.player = player;
        this.town = town;
        this.makerName = makerName;
        this.skill = skill;
        this.startDay = startDay;
    }

    public long deadline() {
        return startDay + DEADLINE_DAYS;
    }

    public boolean late(long day) {
        return status == Status.OPEN && day > deadline();
    }

    public boolean complete() {
        return needs.stream().allMatch(Need::met);
    }

    /**
     * Someone brings {@code count} of something that matches need {@code index}; returns how many were taken (never
     * more than is still missing).
     */
    public int deliver(int index, int count, UUID helper) {
        if (status != Status.OPEN || index < 0 || index >= needs.size()) return 0;
        Need n = needs.get(index);
        int took = Math.min(count, n.missing());
        if (took > 0) {
            n.delivered += took;
            if (helper != null && !helpers.contains(helper)) helpers.add(helper);
        }
        return took;
    }
}
