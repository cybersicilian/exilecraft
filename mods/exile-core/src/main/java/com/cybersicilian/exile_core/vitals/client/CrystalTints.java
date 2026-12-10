package com.cybersicilian.exile_core.vitals.client;

import com.cybersicilian.exile_core.vitals.Crystals;
import net.minecraft.util.FastColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Tints the crystal blocks, shards and crystal items (pale stand-in faces) in each kind's colour; #3108 draws real faces. */
public final class CrystalTints {
    private CrystalTints() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterColorHandlersEvent.Block e) -> {
            for (Crystals.Kind k : Crystals.Kind.values()) {
                for (Crystals.Stage s : Crystals.Stage.values()) e.register((st, l, p, i) -> i == 0 ? FastColor.ARGB32.opaque(k.colour) : -1, Crystals.block(k, s));
            }
        });
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> {
            for (Crystals.Kind k : Crystals.Kind.values()) {
                e.register((st, i) -> i == 0 ? FastColor.ARGB32.opaque(k.colour) : -1, Crystals.shard(k), k.crystal());
            }
        });
    }
}
