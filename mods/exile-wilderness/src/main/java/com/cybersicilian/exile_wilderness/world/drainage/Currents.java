package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A river's current where its water is plain. Streams, and the top of a river biome's rivers ({@link Rivers}), need none
 * of this: they are running water (StreamWaterBlock), which vanilla's own fluid push carries downstream, a ridden boat
 * included (#1581). A river's deeper water, and all of it in chunks made before rivers ran, is plain, so what floats or
 * swims in it is pushed here the way the land drains, at the config's push. Fish and squid hold against it, and a lake
 * is still. A boat someone steers moves on their own game, so plain water does not push it.
 */
final class Currents {
    /** Ticks between pushes. */
    private static final int EVERY = 2;

    private Currents() {
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        // each swimmer is pushed every other tick, twice as hard (FPS pass, 4 Dec): half the block and biome reads
        if ((e.tickCount + e.getId()) % EVERY != 0 || !e.isInWater() || e.isPassenger() || e instanceof WaterAnimal || !(e.level() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (e instanceof Player p && (p.isSpectator() || p.getAbilities().flying)
                || e instanceof Boat b && b.getControllingPassenger() != null) {
            return;
        }
        if (running(level, e.blockPosition()) || running(level, e.blockPosition().above())) {
            return; // vanilla's own fluid push has it
        }
        Drainage.Planned planned = Drainage.now();
        if (planned == null) {
            return;
        }
        Channel ch = planned.channel();
        DrainagePlan plan = ch.plan();
        int cell = ch.cellAt(e.getBlockX(), e.getBlockZ());
        if (cell < 0) {
            return;
        }
        // A planned stream or lake runs (or stands) by its own water; of the rest only a river runs.
        if (plan.wet(cell) || !level.getBiome(e.blockPosition()).is(BiomeTags.IS_RIVER)) {
            return;
        }
        double[] f = ch.toward(cell, plan.parent(cell));
        double push = planned.config().current() * EVERY;
        e.push(f[0] * push, 0, f[1] * push);
        if (e instanceof ServerPlayer sp) {
            sp.hurtMarked = true; // the player's own game moves them, so tell it
        }
    }

    private static boolean running(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof StreamWaterBlock;
    }
}
