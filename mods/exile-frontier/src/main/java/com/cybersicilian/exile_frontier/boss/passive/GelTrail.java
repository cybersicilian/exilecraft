package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * A wet trail where a boss slid (the Ooze Regent's row, {@code docs/bosses/wreck-and-passives.md}, #2717): every cell
 * under its body as it moves on the ground is slick for {@link #LASTS} ticks. A slick cell drips the boss's own
 * {@code drip} so it is plainly seen, and a player standing on one is slowed while they stand there (Slowness I,
 * renewed, gone a second after they step off). It hurts nobody and changes no block; it dries by itself and ends with
 * the fight.
 */
public final class GelTrail implements Passive {
    /** Ticks a cell stays slick. */
    public static final int LASTS = 100;
    /** The most cells kept wet at once; the oldest dry first. */
    private static final int MOST = 400;
    private static final int LAY_EVERY = 4, SHOW_EVERY = 10, SLOW_EVERY = 5, SLOW_TICKS = 25;
    private final Map<BlockPos, Long> wet = new HashMap<>();
    private final double reach;
    private final ParticleOptions drip;
    private BlockPos last = BlockPos.ZERO;

    /** A trail as wide as {@code reach} blocks either side of its middle, shown in {@code drip}. */
    public GelTrail(double reach, ParticleOptions drip) {
        this.reach = reach;
        this.drip = drip;
    }

    /** Whether {@code pos} is slick now, for tests. */
    public boolean slick(BlockPos pos) {
        return wet.containsKey(pos);
    }

    @Override
    public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
        long now = level.getGameTime();
        BlockPos feet = boss.blockPosition();
        if (boss.onGround() && !feet.equals(last) && boss.tickCount % LAY_EVERY == 0) {
            last = feet;
            int r = Mth.floor(reach);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > reach * reach || wet.size() >= MOST) continue;
                    wet.put(feet.offset(dx, 0, dz), now + LASTS);
                }
            }
        }
        if (wet.isEmpty()) return;
        boolean show = boss.tickCount % SHOW_EVERY == 0;
        for (Iterator<Map.Entry<BlockPos, Long>> it = wet.entrySet().iterator(); it.hasNext();) {
            Map.Entry<BlockPos, Long> cell = it.next();
            if (cell.getValue() <= now) {
                it.remove();
            } else if (show && boss.getRandom().nextInt(3) == 0) {
                BlockPos p = cell.getKey();
                level.sendParticles(drip, p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 1, 0.3, 0.02, 0.3, 0.0);
            }
        }
        if (boss.tickCount % SLOW_EVERY != 0) return;
        for (Player p : level.players()) {
            if (p.isSpectator() || p.isCreative() || !p.onGround() || !wet.containsKey(p.blockPosition())) continue;
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 0, true, false, true));
        }
    }

    @Override
    public void end(FrontierBoss boss, ServerLevel level, boolean won) {
        wet.clear();
    }
}
