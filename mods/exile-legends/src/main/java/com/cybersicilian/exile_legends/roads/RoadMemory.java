package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.crime.RoadRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** The same trip can reappear with a fresh walker, including a carter reconstructed from a trade row. */
final class RoadMemory {
    record Named(String dimension, double x, double z, long day) {}
    final List<Named> feared = new ArrayList<>();
    private final Map<UUID,Passage> trips = new HashMap<>();

    private static final class Passage {
        double keepThrough;
        boolean scattered;
        final Set<Long> tolls = new HashSet<>();
    }

    boolean paid(UUID trip, long sign) {
        Passage p = trips.get(trip);
        return p != null && p.tolls.contains(sign);
    }

    boolean scattered(UUID trip) {
        Passage p = trips.get(trip);
        return p != null && p.scattered;
    }

    private Passage remember(Traveler t, double now) {
        Passage p = trips.computeIfAbsent(t.id, key -> new Passage());
        p.keepThrough = Math.max(now,t.departDay + t.travelDays) + 2;
        return p;
    }

    void pay(Traveler t, long sign, double now) { remember(t,now).tolls.add(sign); }
    void scatter(Traveler t, double now) { remember(t,now).scattered = true; }

    boolean prune(long day, double now, List<Traveler> active) {
        boolean changed = feared.removeIf(n -> day - n.day() >= RoadRules.FEARED_DAYS);
        if (trips.isEmpty()) return changed;
        Set<UUID> moving = new HashSet<>();
        for (Traveler t : active) if (t.status == Traveler.Status.ON_ROAD) moving.add(t.id);
        return trips.entrySet().removeIf(e -> e.getValue().keepThrough < now && !moving.contains(e.getKey())) || changed;
    }

    void save(CompoundTag tag) {
        var named = new ListTag();
        for (Named n : feared) {
            var c = new CompoundTag();
            c.putString("level",n.dimension());
            c.putDouble("x",n.x());
            c.putDouble("z",n.z());
            c.putLong("day",n.day());
            named.add(c);
        }
        tag.put("feared",named);
        var passages = new ListTag();
        trips.forEach((id,p) -> {
            var c = new CompoundTag();
            c.putUUID("trip",id);
            c.putDouble("through",p.keepThrough);
            c.putBoolean("scattered",p.scattered);
            c.putLongArray("tolls",p.tolls.stream().mapToLong(Long::longValue).toArray());
            passages.add(c);
        });
        tag.put("passages",passages);
    }

    void load(CompoundTag tag) {
        for (Tag entry : tag.getList("feared",Tag.TAG_COMPOUND)) {
            var c = (CompoundTag)entry;
            feared.add(new Named(c.getString("level"),c.getDouble("x"),c.getDouble("z"),c.getLong("day")));
        }
        for (Tag entry : tag.getList("passages",Tag.TAG_COMPOUND)) {
            var c = (CompoundTag)entry;
            if (!c.hasUUID("trip")) continue;
            var p = new Passage();
            p.keepThrough = c.getDouble("through");
            p.scattered = c.getBoolean("scattered");
            for (long sign : c.getLongArray("tolls")) p.tolls.add(sign);
            trips.put(c.getUUID("trip"),p);
        }
    }
}
