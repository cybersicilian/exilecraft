package com.cybersicilian.exile_wilderness.client.gpu;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.*;

/** Intervals between world-render milestones include all mods drawing there. No GL state spans a callback. */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class WorldTimings {
    private static final WorldTimings ACTIVE = DrawStats.enabled() ? new WorldTimings() : null;
    private final DrawStats[] spans = {
        new DrawStats("world-terrain", true), new DrawStats("world-entities", true),
        new DrawStats("world-block-entities", true), new DrawStats("world-translucent", true),
        new DrawStats("world-particles", true), new DrawStats("world-weather", true)
    };
    private int pending = -1;

    @SubscribeEvent
    static void stage(RenderLevelStageEvent event) {
        if (ACTIVE == null) return;
        var stage = event.getStage();
        if (stage == AFTER_SKY) ACTIVE.mark(0);
        else if (stage == AFTER_CUTOUT_BLOCKS) ACTIVE.mark(1);
        else if (stage == AFTER_ENTITIES) ACTIVE.mark(2);
        else if (stage == AFTER_BLOCK_ENTITIES) ACTIVE.mark(3);
        else if (stage == AFTER_TRIPWIRE_BLOCKS) ACTIVE.mark(4);
        else if (stage == AFTER_PARTICLES) ACTIVE.mark(5);
        else if (stage == AFTER_WEATHER) ACTIVE.mark(6);
        else if (stage == AFTER_LEVEL) ACTIVE.mark(-1);
    }

    @SubscribeEvent
    static void frame(RenderFrameEvent.Post event) {
        if (ACTIVE != null) ACTIVE.mark(-1);
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (ACTIVE != null) ACTIVE.close();
    }

    // A shader or renderer may skip or repeat a stage. Never attribute an incomplete interval.
    void mark(int milestone) {
        if (pending >= 0) {
            if (milestone == pending + 1) spans[pending].end();
            else spans[pending].cancelInterval();
        }
        pending = milestone >= 0 && milestone < spans.length ? milestone : -1;
        if (pending >= 0) spans[pending].begin();
    }

    int completed(int index) { return spans[index].count(); }

    void close() {
        mark(-1);
        for (var span : spans) span.close();
    }
}
