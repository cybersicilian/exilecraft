package com.cybersicilian.exile.rules.order;

import com.cybersicilian.exile.rules.story.Reward;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Each character's standing and rank with each core faction (docs/factions.md § Joining and ranks, #2112), keyed by
 * {@code Characters.id} as claims are. Join all freely: no rank closes another faction. A rank is earned once (by the
 * order line's beats, whose titles map to ranks by {@link #rankOf}) and is held while the character keeps the standing
 * it needs; below that the rank stays earned but its power is not theirs until the standing comes back. A faction locked
 * to towns (the Hollowed) is sworn to first, by one of its oaths; a sworn character is left be by its bands. Pure: the
 * Legends adapter saves {@link #entries()} and puts them back with {@link #restore}.
 */
public final class CoreStandings {
    public static final int MIN = -100, MAX = 100;

    /** One character with one faction: standing, the highest rank earned, and the oath if they swore one. */
    public record Entry(int standing, int earned, Optional<CoreFaction.Oath> oath) {
        public static final Entry NONE = new Entry(0, 0, Optional.empty());
    }

    /** One saved row. */
    public record Row(UUID character, String faction, Entry entry) {
    }

    private final Map<UUID, Map<String, Entry>> all = new TreeMap<>();

    public Entry entry(UUID character, CoreFaction f) {
        return all.getOrDefault(character, Map.of()).getOrDefault(f.id(), Entry.NONE);
    }

    public int standing(UUID character, CoreFaction f) {
        return entry(character, f).standing();
    }

    /** Moves standing by {@code delta}, within {@link #MIN} to {@link #MAX}; returns the new standing. */
    public int move(UUID character, CoreFaction f, int delta) {
        Entry e = entry(character, f);
        int s = Math.max(MIN, Math.min(MAX, e.standing() + delta));
        put(character, f, new Entry(s, e.earned(), e.oath()));
        return s;
    }

    /**
     * Earns a rank (a beat's title done): the earned rank rises to it, never falls. A faction sworn to earns nothing
     * until the oath is taken. Returns whether the earned rank rose.
     */
    public boolean earn(UUID character, CoreFaction f, int rank) {
        Entry e = entry(character, f);
        if (f.sworn() && e.oath().isEmpty()) return false;
        int r = Math.min(CoreFaction.LEAD, rank);
        if (r <= e.earned()) return false;
        put(character, f, new Entry(e.standing(), r, e.oath()));
        return true;
    }

    /** Earns the rank an order line's title gives, where it gives one. */
    public boolean earn(UUID character, CoreFaction f, Reward.Title.Rank title) {
        int r = rankOf(title);
        return r > 0 && earn(character, f, r);
    }

    /**
     * A titled beat of the order line done (#2112's standing gap: only a beat's ending moves standing, so a title alone
     * would give a rank whose power the character can't hold): earns the title's rank and lifts standing to that
     * rank's need if it was lower. Returns whether the earned rank rose.
     */
    public boolean award(UUID character, CoreFaction f, Reward.Title.Rank title) {
        if (!earn(character, f, title)) return false;
        Entry e = entry(character, f);
        int need = f.rank(e.earned()).standing();
        if (e.standing() < need) put(character, f, new Entry(need, e.earned(), e.oath()));
        return true;
    }

    /** The rank whose power the character has now: the highest earned whose standing they keep; 0 for none. */
    public int rank(UUID character, CoreFaction f) {
        Entry e = entry(character, f);
        for (int r = e.earned(); r >= 1; r--) if (e.standing() >= f.rank(r).standing()) return r;
        return 0;
    }

    /**
     * Swears a character to a faction locked to towns, by one of its oaths: they become its first rank (Sworn), and
     * standing rises to that rank's need if it was lower. Refused (false) when the faction takes no such oath.
     */
    public boolean swear(UUID character, CoreFaction f, CoreFaction.Oath way) {
        if (!f.oaths().contains(way)) return false;
        Entry e = entry(character, f);
        put(character, f, new Entry(Math.max(e.standing(), f.rank(1).standing()), Math.max(1, e.earned()),
                Optional.of(way)));
        return true;
    }

    /** True when the faction's bands leave this character be: they are sworn to it (the kin rule). */
    public boolean spared(UUID character, CoreFaction f) {
        return f.sworn() && entry(character, f).oath().isPresent();
    }

    /**
     * Whether a viewer sees a member's hidden mark (the Vigil): any faction's members are plain to see unless it is
     * hidden; a hidden faction's only to its own ranks or to the law's inquiry.
     */
    public boolean seesMark(UUID viewer, CoreFaction f, boolean inquiry) {
        return !f.hidden() || inquiry || rank(viewer, f) >= 1;
    }

    /** The quartermaster's goods open to this character now. */
    public List<String> stock(UUID character, CoreFaction f) {
        return f.stockAt(rank(character, f));
    }

    /** The core rank an order line's R8 title gives: Friend 1, Warden or Envoy 2, Champion 3, Lead 4; else none. */
    public static int rankOf(Reward.Title.Rank title) {
        return switch (title) {
            case FRIEND -> 1;
            case WARDEN, ENVOY -> 2;
            case CHAMPION -> 3;
            case LEAD -> CoreFaction.LEAD;
            case REEVE -> 0;
        };
    }

    /** Every row, by character then faction, for saving. */
    public List<Row> entries() {
        return all.entrySet().stream().flatMap(c -> c.getValue().entrySet().stream()
                        .map(f -> new Row(c.getKey(), f.getKey(), f.getValue())))
                .sorted(Comparator.comparing(Row::character).thenComparing(Row::faction)).toList();
    }

    public void restore(List<Row> rows) {
        all.clear();
        for (Row r : rows) all.computeIfAbsent(r.character(), k -> new TreeMap<>()).put(r.faction(), r.entry());
    }

    private void put(UUID character, CoreFaction f, Entry e) {
        all.computeIfAbsent(character, k -> new TreeMap<>()).put(f.id(), e);
    }
}
