package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Only CelesTech's versioned mesh hook adds entries. No dedicated thread or timer. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class MachineMeshTicks {
    private MachineMeshTicks() {}

    @SubscribeEvent
    static void afterTick(ClientTickEvent.Post event) {
        PackedMeshes.tick(Util.backgroundExecutor(), CompactPacing.meshIdleTicks(), CompactPacing::cooledMesh);
    }
}
