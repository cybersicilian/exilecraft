package com.cybersicilian.exile_core.food;

import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile_core.mixin.FishingHookAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The taut_line table effect (#97): a fish that bites stays on the hook until you reel it in. Vanilla's line never
 * snaps (the pack has no fishing mod that breaks lines), so the verb is the bite that never gets away: the hook's bite
 * timer is held from running out while its owner has the effect. Server side; the bobber stays dipped.
 */
public final class TautLine {
    /** The bite is topped back up to this many ticks before it can run out. */
    static final int HOLD = 5;

    /** Every server tick of a fishing hook, routed by {@code EntityTicks}. */
    static void onTick(FishingHook hook, ServerLevel level) {
        FishingHookAccess bite = (FishingHookAccess) hook;
        int left = bite.exile$nibble();
        if (left <= 0 || left > HOLD) return;
        if (hook.getPlayerOwner() instanceof ServerPlayer p && TableEffects.has(p, TableEffects.TAUT_LINE)) {
            bite.exile$setNibble(HOLD);
        }
    }
}
