package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.RescuePolicy;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Once-a-day escapes from a blow that would down you (#2421):
 * <ul>
 *   <li><b>Running Away's Live to Run Again</b>: while you sprint away from what struck you, the blow that would down
 *       you misses.</li>
 *   <li><b>Last Legs' Not Today</b>: when you would be downed anyway, you're left at 1 health on the nearest safe block
 *       (dry, solid underfoot, room to stand), out of the fire.</li>
 * </ul>
 * Each keeps the world day it last fired in the player's saved data. Live to Run Again is asked first, so a fleeing
 * player keeps Not Today for later.
 */
public final class LastStandPerks {
    public static final String LIVE_TO_RUN_AGAIN = "running_away.live_to_run_again", NOT_TODAY = "last_legs.not_today";
    static final String RAN_DAY = "exile_live_to_run_again_day", SPARED_DAY = "exile_not_today_day";
    /** Not Today: how far round it looks for a safe block. */
    static final int SAFE_REACH = 6;

    private LastStandPerks() {}

    public static void init() {
        RescuePolicy.init();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LastStandPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LastStandPerks::onDeath);
    }

    /** Takes today's use when it is free; false when it was used today. */
    private static boolean takeToday(ServerPlayer p, String key) {
        long day = p.level().getDayTime() / 24000L;
        CompoundTag saved = p.getPersistentData();
        if (saved.contains(key) && saved.getLong(key) == day) return false;
        saved.putLong(key, day);
        return true;
    }

    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() < p.getHealth() || !p.isSprinting() || !NicheActs.real(p)) return;
        Entity from = e.getSource().getEntity();
        if (from == null || from == p) return;
        Vec3 away = p.position().subtract(from.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4 || p.getDeltaMovement().multiply(1, 0, 1).dot(away) <= 0) return;
        if (!ExileSkills.has(p, LIVE_TO_RUN_AGAIN) || !takeToday(p, RAN_DAY)) return;
        e.setCanceled(true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, NOT_TODAY)
                || !RescuePolicy.available(e, p) || !takeToday(p, SPARED_DAY)) return;
        RescuePolicy.save(e, p, 1.0F, RescuePolicy.Source.NOT_TODAY);
        p.clearFire();
        p.fallDistance = 0;
        BlockPos safe = safeNear(p.level(), p.blockPosition());
        if (safe != null) p.teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6F, 0.8F);
    }

    /** The nearest block a body can stand in: solid below, two clear, dry blocks; where it is when that is safe. */
    private static BlockPos safeNear(Level level, BlockPos at) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-SAFE_REACH, -SAFE_REACH, -SAFE_REACH), at.offset(SAFE_REACH, SAFE_REACH, SAFE_REACH))) {
            double d = p.distSqr(at);
            if (d >= bestDist || !standable(level, p)) continue;
            best = p.immutable();
            bestDist = d;
        }
        return best;
    }

    private static boolean standable(Level level, BlockPos p) {
        BlockPos below = p.below();
        return level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)
                && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && level.getFluidState(p.above()).isEmpty()
                && !level.getBlockState(p).isBurning(level, p) && !level.getBlockState(below).isBurning(level, below);
    }
}
