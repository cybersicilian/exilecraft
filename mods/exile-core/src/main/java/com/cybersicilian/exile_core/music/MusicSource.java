package com.cybersicilian.exile_core.music;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** A server-side location or encounter. Send changes only, so another key can take priority. */
public final class MusicSource {
    private final MusicLayer layer;
    private final String key;
    private final Map<UUID, String> held = new HashMap<>();

    public MusicSource(MusicLayer layer, String key) {
        this.layer = layer;
        this.key = key;
    }

    public void update(ServerPlayer player, String id) {
        UUID uuid = player.getUUID();
        if (id == null) {
            if (held.remove(uuid) != null) ExileMusic.pop(player, layer, key);
        } else if (!id.equals(held.put(uuid, id))) {
            ExileMusic.push(player, layer, key, ExileMusic.track(id));
        }
    }

    public void forget(UUID uuid) {
        held.remove(uuid);
    }
}
