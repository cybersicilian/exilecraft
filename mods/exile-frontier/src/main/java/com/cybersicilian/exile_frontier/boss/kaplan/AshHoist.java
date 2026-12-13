package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The colliers' ash hoist (docs/bosses/23-kaplan.md § Summon and arena, Falling; #1942 slice 2, not compiled): a
 * player who drops into the Pit is hooked and hauled back to the landing over {@link #HAUL} ticks. Hauled, they
 * can't act and can't be hit; set down, it has cost them {@link #COST} of their health and they are Burning.
 * Falling costs time, never a life.
 *
 * <p>The hook and chain are drawn in particles for now (the hoist's own model is art owed).
 */
final class AshHoist {
    static final int HAUL = 100, BURN = 100;
    static final float COST = 0.2F;
    /** Hooked this far under the deck: well below any standing bay, above the lava's top at 41 down. */
    static final double HOOK_UNDER = 24.0;

    private record Haul(Vec3 from, int[] tick) {
    }

    private final KaplanEntity him;
    private final Map<UUID, Haul> hauled = new HashMap<>();

    AshHoist(KaplanEntity him) {
        this.him = him;
    }

    boolean hauling(Player p) {
        return hauled.containsKey(p.getUUID());
    }

    void reset() {
        hauled.clear();
    }

    void tick(ServerLevel level) {
        KaplanArena arena = him.arena();
        for (Player p : level.getEntitiesOfClass(Player.class, arena.pit(),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (hauled.containsKey(p.getUUID()) || p.getY() > arena.walkY() - HOOK_UNDER) continue;
            hauled.put(p.getUUID(), new Haul(p.position(), new int[1]));
            BossSound.play(level, p.position(), "entity.kaplan.cage_chain", 3.0F, 1.2F);
        }
        Vec3 landing = arena.landing();
        Iterator<Map.Entry<UUID, Haul>> it = hauled.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Haul> e = it.next();
            Player p = level.getPlayerByUUID(e.getKey());
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            Haul haul = e.getValue();
            int t = ++haul.tick[0];
            double k = Math.min(1.0, t / (double) HAUL);
            // Straight up the chain first, then swung across to the landing.
            Vec3 top = new Vec3(haul.from.x, landing.y + 3.0, haul.from.z);
            Vec3 at = k < 0.6 ? haul.from.lerp(top, k / 0.6) : top.lerp(landing, (k - 0.6) / 0.4);
            p.teleportTo(at.x, at.y, at.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0.0F;
            p.clearFire();
            // They can't be hit and can't act while the hook has them; all of it wears off by itself.
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 10, 4, false, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 10, 0, false, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 10, 9, false, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 10, 9, false, false, false));
            if (t % 4 == 0) {
                for (double h = 0.5; h <= 6.0; h += 0.75) {
                    level.sendParticles(KaplanEntity.FX.get("iron_chip"), at.x, at.y + 2.0 + h, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            if (t < HAUL) continue;
            it.remove();
            p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            p.removeEffect(MobEffects.FIRE_RESISTANCE);
            p.hurt(BossDamage.blow(him, "kaplan_hoist"), p.getMaxHealth() * COST);
            p.setRemainingFireTicks(BURN);
            him.director().grace(p.getUUID(), level.getGameTime());
        }
    }
}
