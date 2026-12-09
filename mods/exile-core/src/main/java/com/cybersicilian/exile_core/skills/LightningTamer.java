package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Lightning Tamer ({@code engineering.lightning_tamer}, #2421): a bolt that lands on a lightning rod with a holder
 * within {@value #REACH} blocks charges whatever takes energy on the rod's sides (a battery, or a wire set to take
 * energy in, which carries it on to the batteries). The strike's {@value #CHARGE} FE drains into them over a few
 * seconds, as fast as they take it, sparking along the rod while it does. Who keeps the rod isn't recorded, so the
 * holder standing by is the tamer.
 */
final class LightningTamer {
    /** FE one strike carries. */
    static final int CHARGE = 1_000_000;
    /** How near a holder must be to the rod. */
    static final double REACH = 64;
    /** Ticks a strike's charge lasts; what nothing took by then is lost to the ground. */
    static final int LASTS = 200;

    /** A strike still draining from a rod. */
    private static final class Charge {
        final ServerLevel level;
        final BlockPos rod;
        int left = CHARGE;
        int ticks = LASTS;

        Charge(ServerLevel level, BlockPos rod) {
            this.level = level;
            this.rod = rod;
        }
    }

    private static final List<Charge> CHARGES = new ArrayList<>();

    private LightningTamer() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(LightningTamer::onBolt);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!CHARGES.isEmpty()) tick();
        });
    }

    private static void onBolt(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof LightningBolt bolt) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos rod = BlockPos.containing(bolt.getX(), bolt.getY() - 1.0E-6, bolt.getZ());   // LightningBolt's strike position
        if (!(level.getBlockState(rod).getBlock() instanceof LightningRodBlock)) return;
        for (ServerPlayer p : level.players()) {
            if (NicheActs.real(p) && p.distanceToSqr(Vec3.atCenterOf(rod)) <= REACH * REACH && ExileSkills.has(p, EngineeringPerks.LIGHTNING_TAMER)) {
                CHARGES.add(new Charge(level, rod.immutable()));
                return;
            }
        }
    }

    private static void tick() {
        for (Iterator<Charge> it = CHARGES.iterator(); it.hasNext(); ) {
            Charge c = it.next();
            if (--c.ticks < 0 || !c.level.isLoaded(c.rod) || !(c.level.getBlockState(c.rod).getBlock() instanceof LightningRodBlock)) {
                it.remove();
                continue;
            }
            int gave = 0;
            for (Direction d : Direction.values()) {
                if (c.left <= 0) break;
                BlockPos n = c.rod.relative(d);
                if (!c.level.isLoaded(n)) continue;
                IEnergyStorage to = c.level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite());
                if (to == null || !to.canReceive()) continue;
                int took = to.receiveEnergy(c.left, false);
                c.left -= took;
                gave += took;
            }
            if (gave > 0 && c.level.getGameTime() % 5 == 0) {
                Cue.motes(c.level, Vec3.atCenterOf(c.rod), ParticleTypes.ELECTRIC_SPARK, 3, 0.3);
            }
            if (c.left <= 0) {
                Cue.burst(c.level, Vec3.atCenterOf(c.rod), SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.6f, ParticleTypes.ELECTRIC_SPARK, 8);
                it.remove();
            }
        }
    }
}
