package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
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
 * A stream's current: what floats or swims in a stream (items, mobs, an empty boat, a swimming player) is carried
 * downstream, toward the sea, at the config's push; so is anything in a river. Fish and squid hold against it, and a
 * lake is still. A boat someone steers moves on their own game, so it is not pushed here.
 */
final class Currents {
    private Currents() {
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        if (!e.isInWater() || e.isPassenger() || e instanceof WaterAnimal || !(e.level() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (e instanceof Player p && (p.isSpectator() || p.getAbilities().flying)
                || e instanceof Boat b && b.getControllingPassenger() != null) {
            return;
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
        double[] f = ch.flow(cell);
        if (f[0] == 0 && f[1] == 0) {
            // Not a stream: a lake is still, and of the rest only a river runs, the way the land drains.
            if (plan.wet(cell) || !level.getBiome(e.blockPosition()).is(BiomeTags.IS_RIVER)) {
                return;
            }
            f = ch.toward(cell, plan.parent(cell));
        } else {
            int p = plan.parent(cell);
            int low = p >= 0 && plan.wet(p) ? plan.level(p) : plan.grid().seaLevel() - 1;
            if (e.getY() > plan.level(cell) + 2 || e.getY() < low - 6) {
                return; // other water in the same cell: a pond, a cave pool
            }
        }
        double push = planned.config().current();
        e.push(f[0] * push, 0, f[1] * push);
        if (e instanceof ServerPlayer sp) {
            sp.hurtMarked = true; // the player's own game moves them, so tell it
        }
    }
}
