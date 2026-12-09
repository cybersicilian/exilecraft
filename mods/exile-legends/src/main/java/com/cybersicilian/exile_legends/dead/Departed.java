package com.cybersicilian.exile_legends.dead;

import java.util.UUID;

/**
 * A townsperson who died (Living world, idea 4): who, of which town, when and how, and whether they have been
 * buried and their stone carved. No Minecraft types; saved by the world glue as exile_legends_dead.
 */
public final class Departed {
    public final UUID id;
    public final UUID town;
    public final String name;
    public final long diedDay;
    public final String how;
    /** The day they were buried, or -1. */
    public long buriedDay = -1;
    public boolean carved;
    /** Walking as zombie townsfolk: no body to bury, and no shade, until they fall. */
    public boolean risen;
    /** The day they fell after rising, or -1. */
    public long fellDay = -1;
    /** Their shade's entity id while one walks, else null. */
    public UUID shade;
    /** Set once the Chronicle has noted their shade, so it is noted once. */
    public boolean shadeRecorded;
    /** Who they were to look at: a specialist's id and a trade, each "" for none (a record saved before 2026-12-02). */
    public String specialist = "", trade = "";
    /** Their species (docs/characters.md), "" for a specialist or a record saved before #2102: drawn as the default. */
    public String species = "";

    public Departed(UUID id, UUID town, String name, long diedDay, String how) {
        this.id = id;
        this.town = town;
        this.name = name;
        this.diedDay = diedDay;
        this.how = how;
    }

    /** The day there was a body to bury: the days of grace count from it. */
    public long bodyDay() {
        return fellDay >= 0 ? fellDay : diedDay;
    }

    public boolean buried() {
        return buriedDay >= 0;
    }
}
