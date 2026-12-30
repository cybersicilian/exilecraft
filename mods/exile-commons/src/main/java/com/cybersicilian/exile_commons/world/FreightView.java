package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.sim.SimSetup;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Timed movements for maps. No inventory, payment, loot or interactive caravan identities. */
public final class FreightView {
    private FreightView() {}

    public record Passage(UUID from, UUID to, long left, long arrives) {
        public boolean underway(long now) { return left <= now && now < arrives; }
        public double progress(long now) {
            return Math.clamp((now - left) / (double) (arrives - left), 0, 1);
        }
    }

    // Server thread only. A loaded save must receive a new successful round before showing ships.
    private static final Map<SettlementData, Report> REPORTS = new WeakHashMap<>();
    record Report(long checkpoint, long observed, List<Passage> passages) {
        List<Passage> visible(long saved, long now) {
            return checkpoint == saved && now >= observed && now - observed <= 65 ? passages : List.of();
        }
    }

    static void applied(SettlementData data, List<Passage> passages) {
        REPORTS.put(data, new Report(data.annalCheckpoint, System.currentTimeMillis() / 1000, passages));
    }

    public static List<Passage> current(SettlementData data, long dayTime) {
        if (!SimSetup.annalEnabled()) return fromTraffic(Caravans.traffic(dayTime));
        var report = REPORTS.get(data);
        if (report == null || SimSetup.annal().isEmpty()) return List.of();
        return report.visible(data.annalCheckpoint, System.currentTimeMillis() / 1000);
    }

    public static List<Passage> fromTraffic(Caravans.Traffic traffic) {
        if (!traffic.linked()) return List.of();
        return traffic.loads().stream().filter(c -> c.cargo() > 0 && Double.isFinite(c.cargo()))
                .map(c -> new Passage(c.from(), c.to(), c.leftAt(), c.arrives())).distinct().toList();
    }

    // Optional, like production receipts. A missing or invalid map cannot block an economy checkpoint.
    static List<Passage> read(Object rows, long time, Set<UUID> roster) {
        if (!(rows instanceof List<?> list)) return List.of();
        var result = new LinkedHashSet<Passage>();
        for (var raw : list) {
            if (!(raw instanceof Map<?, ?> row)) return List.of();
            var from = town(row.get("from"), roster);
            var to = town(row.get("to"), roster);
            if (from == null || to == null || from.equals(to)) return List.of();
            long left = tick(row.get("left")), arrives = tick(row.get("arrives"));
            if (left < 0 || left > time || arrives <= time) return List.of();
            result.add(new Passage(from, to, left, arrives));
        }
        return List.copyOf(result);
    }

    private static UUID town(Object value, Set<UUID> roster) {
        if (!(value instanceof String name) || name.length() != 36) return null;
        try {
            var id = UUID.fromString(name);
            return id.toString().equals(name) && roster.contains(id) ? id : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static long tick(Object value) {
        if (!(value instanceof Number n) || !(n.doubleValue() >= 0 && n.doubleValue() < 0x1p63)) return -1;
        return n.doubleValue() == n.longValue() ? n.longValue() : -1;
    }
}
