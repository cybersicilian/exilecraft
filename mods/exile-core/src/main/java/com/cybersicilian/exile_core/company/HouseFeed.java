package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company.Banner;
import com.cybersicilian.exile_core.company.CompanyNet.Houses;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;

/** Public nameplate and cloak data only. All viewers see the same rows, so build each
 * packet once. Never send a delta to a new connection or after a failed send. */
final class HouseFeed {
    record Row(String name, Optional<Banner> banner) {}

    private Map<UUID, Row> previous = Map.of();
    private final Map<ServerPlayer, Boolean> ready = new WeakHashMap<>();

    void clear() {
        previous = Map.of();
        ready.clear();
    }

    void forget(ServerPlayer player) { ready.remove(player); }

    void update(List<ServerPlayer> players) {
        Map<UUID, Row> now = new HashMap<>();
        for (ServerPlayer p : players)
            Fellows.house(p).ifPresent(h -> now.put(p.getUUID(), new Row(h.name(), h.banner())));

        Houses delta = packet(previous, now, false);
        Houses full = null;
        for (ServerPlayer p : players) {
            Houses message = delta;
            if (!ready.containsKey(p)) {
                if (full == null) full = packet(Map.of(), now, true);
                message = full;
            }
            if (message == null) continue;
            if (ToClient.send(p, message)) ready.put(p, true);
            else forget(p);
        }
        previous = now;
    }

    /** An id alone removes a row. A full packet can be empty to clear the old world. */
    static Houses packet(Map<UUID, Row> before, Map<UUID, Row> now, boolean full) {
        ListTag list = new ListTag();
        now.forEach((id, row) -> {
            if (!full && row.equals(before.get(id))) return;
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("name", row.name());
            row.banner().ifPresent(b -> t.put("banner", CompanyRegister.banner(b)));
            list.add(t);
        });
        if (!full) {
            for (UUID id : before.keySet()) if (!now.containsKey(id)) {
                CompoundTag t = new CompoundTag();
                t.putUUID("id", id);
                list.add(t);
            }
            if (list.isEmpty()) return null;
        }
        CompoundTag data = new CompoundTag();
        data.putBoolean("full", full);
        data.put("houses", list);
        return new Houses(data);
    }
}
