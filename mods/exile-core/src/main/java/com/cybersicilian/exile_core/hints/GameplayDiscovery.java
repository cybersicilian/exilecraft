package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile_core.data.ExileXp;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Successful actions with no existing item or skill first. Keys persist in character saves. */
public enum GameplayDiscovery {
    PROPS("props"), PRICES("prices"), GEMS("gems"), LOADOUT("loadout"), RELIEF("relief"),
    LIVESTOCK("livestock"), PEACE("peace"), STORM("storm"), WARD("ward");

    final String key;

    GameplayDiscovery(String topic) {
        key = "discovery:" + topic;
    }

    public void record(@Nullable Player player) {
        if (player instanceof ServerPlayer p && !(p instanceof FakePlayer) && !p.isSpectator()) {
            record(ExileXp.of(p).progress());
        }
    }

    void record(Progress progress) {
        // The next normal LoadingTopics sync sees the first. No XP, tutorial or extra packet.
        progress.first(key);
    }
}
