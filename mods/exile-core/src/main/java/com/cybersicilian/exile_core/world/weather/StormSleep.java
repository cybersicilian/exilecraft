package com.cybersicilian.exile_core.world.weather;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player.BedSleepingProblem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

/**
 * Sleeping through a daytime thunderstorm, as vanilla allows, under a local weather engine: vanilla's "is it day"
 * check darkens the sky only for its own world-wide thunder, which the engine leaves off, so the bed asks
 * {@link Sky#thunderingAt} instead (#510). Monsters nearby still keep you awake.
 */
public final class StormSleep {
    private StormSleep() {}

    static void init(IEventBus game) {
        game.addListener(StormSleep::onTrySleep);
        game.addListener(StormSleep::onContinueSleeping);
    }

    static void onTrySleep(CanPlayerSleepEvent e) {
        if (e.getProblem() != BedSleepingProblem.NOT_POSSIBLE_NOW || !stormOver(e.getLevel(), e.getPos())) return;
        e.setProblem(monstersNear(e.getEntity(), e.getPos()) ? BedSleepingProblem.NOT_SAFE : null);
    }

    static void onContinueSleeping(CanContinueSleepingEvent e) {
        if (e.getProblem() != BedSleepingProblem.NOT_POSSIBLE_NOW || e.mayContinueSleeping()) return;
        Level level = e.getEntity().level();
        if (e.getEntity().getSleepingPos().map(bed -> stormOver(level, bed)).orElse(false)) e.setContinueSleeping(true);
    }

    /** A local thunderstorm is over {@code pos}, one vanilla's own thunder doesn't already account for. */
    static boolean stormOver(Level level, BlockPos pos) {
        return Sky.local(level) && !level.isClientSide() && !level.isThundering() && Sky.thunderingAt(level, pos);
    }

    /** Vanilla's own check: a monster within 8 blocks across and 5 up or down of the bed keeps a survival player up. */
    public static boolean monstersNear(ServerPlayer player, BlockPos bed) {
        if (player.isCreative()) return false;
        Vec3 v = Vec3.atBottomCenterOf(bed);
        AABB box = new AABB(v.x - 8, v.y - 5, v.z - 8, v.x + 8, v.y + 5, v.z + 8);
        return !player.level().getEntitiesOfClass(Monster.class, box, m -> m.isPreventingPlayerRest(player)).isEmpty();
    }
}
