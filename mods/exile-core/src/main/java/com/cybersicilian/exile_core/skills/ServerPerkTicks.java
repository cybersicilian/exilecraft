package com.cybersicilian.exile_core.skills;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Normal-priority server perks in registration order. Client players skip the entire group. */
final class ServerPerkTicks {
    private static final List<Consumer<PlayerTickEvent.Post>> HOOKS = new CopyOnWriteArrayList<>();

    static {
        NeoForge.EVENT_BUS.addListener(ServerPerkTicks::tick);
    }

    private ServerPerkTicks() {}

    static void add(Consumer<PlayerTickEvent.Post> hook) {
        HOOKS.add(hook);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer)) return;
        for (var hook : HOOKS) hook.accept(event);
    }
}
