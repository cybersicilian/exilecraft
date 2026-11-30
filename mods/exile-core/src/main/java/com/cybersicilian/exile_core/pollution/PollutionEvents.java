package com.cybersicilian.exile_core.pollution;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Game-bus side of pollution: track loaded chunks, step the model on its interval, slow crops. */
public final class PollutionEvents {
    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load e) {
        if (e.getLevel() instanceof ServerLevel sl && e.getChunk() instanceof LevelChunk chunk) PollutionService.INSTANCE.track(sl, chunk);
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel sl) PollutionService.INSTANCE.untrack(sl, e.getChunk().getPos());
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent e) { PollutionService.INSTANCE.clear(); }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || !PollutionConfig.enabled()) return;
        long interval = Math.max(1, Math.round(PollutionTable.INSTANCE.model().stepSeconds() * 20));
        if (sl.getGameTime() % interval == 0) PollutionService.INSTANCE.step(sl);
    }

    /** Crops in polluted air skip growth ticks with probability {@code 1 - cropGrowth}. */
    @SubscribeEvent
    public void onCropGrow(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || !PollutionConfig.enabled()) return;
        double growth = PollutionService.INSTANCE.cropGrowth(sl, e.getPos());
        if (growth < 1.0 && sl.random.nextDouble() >= growth) e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }
}
