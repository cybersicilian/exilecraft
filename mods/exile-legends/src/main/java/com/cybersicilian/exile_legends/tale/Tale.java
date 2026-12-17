package com.cybersicilian.exile_legends.tale;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Something going on between two townsfolk that can come out more than one way: a feud, a debt, a death held against
 * someone, a promise to the dead. It opens on a thing that happened (never on a script), keeps why, moves a step a day
 * ({@link TaleRules}), and a player can take a hand in it ({@link TaleTalk}). Names are kept so a tale can still be told
 * once one of the two is dead or gone. No Minecraft types; saved by {@link TaleCodec}.
 */
public final class Tale {
    public enum Kind {
        /** {@code a} and {@code b} are at odds; {@link #heat} says how badly. */
        FEUD,
        /** {@code a} owes {@code b} {@link #owed} copper. */
        DEBT,
        /** {@code a} holds the death of {@link #detail} against {@code b}, who had the watch. */
        BLAME,
        /** {@code a} means to be as good at their trade as {@code b}, their dead master, was ({@link #owed}: the level). */
        VOW;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return null;
        }
    }

    /** Beats a tale remembers; the first (how it began) is always kept. */
    static final int BEATS = 12;

    /** One thing that happened in it, and the day. */
    public record Beat(long day, String what) {}

    public final UUID id;
    public final UUID town;
    public final Kind kind;
    public final UUID a, b;
    public final String aName, bName;
    /** Why it began: "quarrel", "blows", "heart", "debt", "death", "outdone", "watch", "promise". */
    public final String cause;
    /** Whoever or whatever the cause is about (the dead, the one they both loved, a trade), or "". */
    public final String detail;
    /** The dead a BLAME is about, or null. */
    public final UUID about;
    public final long since;
    public int heat;
    public long owed;
    /** The character who has brought one side round, and the side they brought; null until someone has. */
    public UUID broker, agreed;
    /** The good the other side of a hot feud wants brought before they let it go ("": words are enough). */
    public String gift = "";
    /** VOW: the day the apprentice was last brought something to practise on, or -1. */
    public long helped = -1;
    /** The characters who took on what this tale's asker wants ({@link TaleErrands}). */
    public final java.util.Set<UUID> takers = new java.util.HashSet<>();
    /** How it came out ("" while it goes on), and the day. */
    public String ended = "";
    public long endedOn = -1;
    public final List<Beat> beats = new ArrayList<>();

    public Tale(UUID id, UUID town, Kind kind, UUID a, String aName, UUID b, String bName, String cause, String detail,
                UUID about, long since) {
        this.id = id;
        this.town = town;
        this.kind = kind;
        this.a = a;
        this.aName = aName;
        this.b = b;
        this.bName = bName;
        this.cause = cause;
        this.detail = detail == null ? "" : detail;
        this.about = about;
        this.since = since;
    }

    public boolean open() {
        return ended.isEmpty();
    }

    public boolean of(UUID who) {
        return a.equals(who) || b.equals(who);
    }

    public boolean between(UUID x, UUID y) {
        return of(x) && of(y) && !x.equals(y);
    }

    /** The other one's name, as {@code who} would say it. */
    public String otherName(UUID who) {
        return a.equals(who) ? bName : aName;
    }

    public UUID other(UUID who) {
        return a.equals(who) ? b : a;
    }

    /** The day something last happened in it. */
    public long turned() {
        return beats.isEmpty() ? since : beats.get(beats.size() - 1).day();
    }

    public boolean had(String what) {
        return beats.stream().anyMatch(x -> x.what().equals(what));
    }

    void beat(String what, long day) {
        beats.add(new Beat(day, what));
        while (beats.size() > BEATS) beats.remove(1);
    }

    void end(String how, long day) {
        beat(how, day);
        ended = how;
        endedOn = day;
    }
}
