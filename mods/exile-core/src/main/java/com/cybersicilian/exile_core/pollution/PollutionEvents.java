package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile_core.world.GrowRooms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Game-bus side of pollution: track loaded chunks, step the model on its interval, slow crops outside clean greenhouses. */
public final class PollutionEvents {
    /** Set while a carbon-fed crop takes its second step, so that step is not fed again. */
    private boolean feeding;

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

    /**
     * Crops in sooty air (#2639: the soot share, not the whole air) skip growth ticks with probability {@code 1 - cropGrowth}, unless they stand in a clean
     * greenhouse (sealed and filtered, {@code GrowRooms.cleanAir}, #2385). The room is scanned only when the air slows
     * the crop at all, and only once the dice say it would skip.
     */
    @SubscribeEvent
    public void onCropGrow(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || !PollutionConfig.enabled()) return;
        double growth = PollutionService.INSTANCE.cropGrowth(sl, e.getPos());
        if (growth >= 1.0 || sl.random.nextDouble() < growth) return;
        if (Toxins.growth(growth, GrowRooms.cleanAir(sl, e.getPos())) < 1.0) e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    /**
     * Carbon dioxide feeds a lamp-lit room's crops (#3120, {@link GrowRoom#carbonFeed}): a crop that has just grown
     * where the air holds carbon dioxide, in a room that passes LIT ({@code GrowRooms.lampLit}), may grow a second
     * step at once; that step takes the room's {@code uptake} of carbon dioxide out of the chunk's air and shows as a
     * few green motes over the crop. The room is scanned only once the dice say the crop would be fed.
     */
    @SubscribeEvent
    public void onCropGrown(CropGrowEvent.Post e) {
        if (feeding || !(e.getLevel() instanceof ServerLevel sl) || !PollutionConfig.enabled()) return;
        BlockPos pos = e.getPos();
        GrowRoom.Carbon carbon = GrowRooms.INSTANCE.carbon();
        double chance = GrowRoom.carbonFeed(PollutionService.INSTANCE.compoundAt(sl, pos, Compound.CARBON_DIOXIDE), carbon);
        if (chance <= 0 || sl.random.nextDouble() >= chance) return;
        BlockState state = sl.getBlockState(pos);
        if (!state.isRandomlyTicking() || !GrowRooms.lampLit(sl, pos, state)) return;
        feeding = true;
        try {
            state.randomTick(sl, pos, sl.random);
        } finally {
            feeding = false;
        }
        if (sl.getBlockState(pos) == state) return;   // the second step did not take (its own dice, or it is ripe)
        PollutionService.INSTANCE.take(sl, pos, Compound.CARBON_DIOXIDE, carbon.uptake());
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 3, 0.25, 0.2, 0.25, 0);
    }
}
