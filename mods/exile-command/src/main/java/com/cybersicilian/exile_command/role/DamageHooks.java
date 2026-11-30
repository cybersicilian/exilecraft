package com.cybersicilian.exile_command.role;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Feeds the {@link DamageLedger}: explosions not set off by a player (event), blocks a mob destroys
 * ({@code mixin/LevelDestroyBlockMixin}), doors a mob breaks down ({@code mixin/BreakDoorGoalMixin}) and blocks fire
 * burns out ({@code mixin/FireBurnOutMixin}). A player
 * placing a block on a recorded spot clears it: the player rebuilt it, or wants something else there.
 */
public final class DamageHooks {
    private DamageHooks() {
    }

    /** A mob (never a player) is about to remove the block at {@code pos}. */
    public static void mobRemoves(Level level, BlockPos pos, Entity by) {
        if (by instanceof Player || !(level instanceof ServerLevel server)) return;
        DamageLedger.get(server).record(server, pos);
    }

    /** Fire is about to burn out the block at {@code pos} ({@code mixin/FireBurnOutMixin}). */
    public static void burnsOut(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) DamageLedger.get(server).record(server, pos);
    }

    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity cause = event.getExplosion().getIndirectSourceEntity();
        if (cause instanceof Player) return; // the player's own blasting is building, not damage
        DamageLedger ledger = DamageLedger.get(level);
        for (BlockPos p : event.getAffectedBlocks()) ledger.record(level, p);
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player && event.getLevel() instanceof ServerLevel level) {
            DamageLedger.get(level).clear(event.getPos());
        }
    }
}
