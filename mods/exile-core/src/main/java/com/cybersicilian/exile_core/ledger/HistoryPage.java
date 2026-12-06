package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile.rules.annals.EventSort;
import com.cybersicilian.exile.rules.annals.Recall;
import com.cybersicilian.exile.rules.annals.Timeline;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.history.Annals;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's History page (docs/history-skill.md): what this character knows of what happened, here and everywhere,
 * on one timeline. Sent inside the Ledger's pages under {@value #KEY}; the client keeps the last in {@link #latest}.
 * Only what is known or glimpsed leaves the server, with each year's tally; the blanks only for a historian who sees them.
 */
public record HistoryPage(long first, long now, List<Timeline.Year> here, List<Timeline.Year> world, List<Row> rows) {
    public static final String KEY = "history";
    /** The newest rows sent for each of here and everywhere; the tallies count them all. */
    static final int ROWS = 160;
    /** Server: each player's chosen years {from, to}; rows are sent for those years only, so deep years can be asked for. */
    private static final Map<UUID, long[]> CHOSEN = new ConcurrentHashMap<>();
    public static final HistoryPage EMPTY = new HistoryPage(0, 0, List.of(), List.of(), List.of());
    /** Client: the page from the last Ledger the server sent. */
    public static HistoryPage latest = EMPTY;

    /** One event: its line when known, "" when only glimpsed; where it lies, if its trail is followed. */
    public record Row(long year, String line, EventSort sort, boolean here, boolean trail, int x, int z) {
        public boolean known() { return !line.isEmpty(); }
    }

    /** The chosen years, "from,to"; anything else clears them. */
    public static void choose(ServerPlayer p, String arg) {
        String[] s = arg.split(",");
        try {
            long a = Long.parseLong(s[0].trim()), b = Long.parseLong(s[1].trim());
            CHOSEN.put(p.getUUID(), new long[] {Math.min(a, b), Math.max(a, b)});
        } catch (RuntimeException e) {
            CHOSEN.remove(p.getUUID());
        }
    }

    public static void forget(UUID id) { CHOSEN.remove(id); }

    private record Found(Event event, long year, boolean here, boolean known) {}

    public static CompoundTag write(ServerPlayer p) {
        Annals annals = p.getData(History.ANNALS);
        int level = ExileSkills.level(p, Skill.require(History.SKILL));
        boolean blanks = level >= Recall.BLANKS_AT, trail = ExileSkills.has(p, "history.cold_trail");
        String dim = p.level().dimension().location().toString();
        Map<Long, int[]> here = new TreeMap<>(), world = new TreeMap<>();
        List<Found> found = new ArrayList<>();
        for (Event e : ExileServices.chronicle().events(p.server)) {
            boolean known = annals.knows(e.id()), glimpsed = !known && annals.glimpsed(e.id());
            if (!known && !glimpsed && !blanks) continue;
            long year = Reckonings.FALL.date(e.dated()).year();
            boolean near = e.within(dim, p.getX(), p.getZ(), Recall.HERE);
            tally(world, year, known, glimpsed);
            if (near) tally(here, year, known, glimpsed);
            if (known || glimpsed) found.add(new Found(e, year, near, known));
        }
        found.sort(Comparator.comparingLong((Found f) -> f.event().dated()).reversed());
        ListTag rows = new ListTag();
        int[] left = {ROWS, ROWS};
        long[] chosen = CHOSEN.get(p.getUUID());
        for (Found f : found) {
            if (chosen != null && (f.year() < chosen[0] || f.year() > chosen[1])) continue;
            if (left[f.here() ? 0 : 1]-- <= 0) continue;
            Event e = f.event();
            CompoundTag t = new CompoundTag();
            t.putLong("year", f.year());
            if (f.known()) t.putString("line", ExileServices.chronicle().line(p.server, e));
            t.putString("sort", EventSort.of(e.kind()).name());
            t.putBoolean("here", f.here());
            if (!f.known() && trail && e.dimension().equals(dim)) {
                t.putIntArray("at", new int[] {e.x(), e.z()});
            }
            rows.add(t);
        }
        long now = WorldCalendar.date(p.server).year();
        CompoundTag t = new CompoundTag();
        t.putLong("first", world.isEmpty() ? now : Math.min(now, world.keySet().iterator().next()));
        t.putLong("now", now);
        t.putLongArray("here", pack(here));
        t.putLongArray("world", pack(world));
        t.put("rows", rows);
        return t;
    }

    private static void tally(Map<Long, int[]> years, long year, boolean known, boolean glimpsed) {
        int[] n = years.computeIfAbsent(year, y -> new int[3]);
        if (known) n[0]++;
        if (glimpsed) n[1]++;
        n[2]++;
    }

    private static long[] pack(Map<Long, int[]> years) {
        long[] out = new long[years.size() * 4];
        int i = 0;
        for (Map.Entry<Long, int[]> e : years.entrySet()) {
            out[i++] = e.getKey();
            for (int n : e.getValue()) out[i++] = n;
        }
        return out;
    }

    private static List<Timeline.Year> unpack(long[] packed) {
        List<Timeline.Year> out = new ArrayList<>();
        for (int i = 0; i + 3 < packed.length; i += 4) {
            out.add(new Timeline.Year(packed[i], (int) packed[i + 1], (int) packed[i + 2], (int) packed[i + 3]));
        }
        return List.copyOf(out);
    }

    public static HistoryPage read(CompoundTag t) {
        List<Row> rows = new ArrayList<>();
        ListTag l = t.getList("rows", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag r = l.getCompound(i);
            EventSort sort;
            try {
                sort = EventSort.valueOf(r.getString("sort"));
            } catch (IllegalArgumentException ex) {
                sort = EventSort.LIFE;
            }
            int[] at = r.getIntArray("at");
            rows.add(new Row(r.getLong("year"), r.getString("line"), sort, r.getBoolean("here"), at.length == 2,
                    at.length == 2 ? at[0] : 0, at.length == 2 ? at[1] : 0));
        }
        return new HistoryPage(t.getLong("first"), t.getLong("now"), unpack(t.getLongArray("here")), unpack(t.getLongArray("world")),
                List.copyOf(rows));
    }
}
