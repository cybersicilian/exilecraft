package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/** Resolve one landing after optional movement mods have handled it. Only the chosen action trains. */
public final class Landing {
    public static final ResourceLocation TIMED = ResourceLocation.fromNamespaceAndPath("parcool", "breakfall");
    static final String BREAKFALL_KEY = "breakfall";
    public static final long GAP = 100;
    private static final Map<ServerPlayer, Long> TIMED_AT = new WeakHashMap<>();

    private Landing() {}

    /** Called inside ParCool's server-side onLand. A stamp belongs to this player and landing tick only. */
    public static void timed(ServerPlayer p) {
        TIMED_AT.put(p, p.serverLevel().getGameTime());
    }

    /** True if a technique took the landing, including a perfectly timed roll that canceled damage. */
    public static boolean resolve(ServerPlayer p, LivingFallEvent e, float threshold) {
        Long at = TIMED_AT.remove(p);
        if (e.getDistance() <= threshold) return false;
        if (at != null && at == p.serverLevel().getGameTime()) {
            if (NicheActs.rationed(p, BREAKFALL_KEY, GAP)) ActXpTable.award(p, TIMED, null, 0);
            return true;
        }
        if (e.isCanceled() || e.getDamageMultiplier() <= 0) return false;
        if (StancePerks.canFlare(p)) {
            StancePerks.flare(p, e);
            return true;
        }
        if (!p.isShiftKeyDown()) return false;
        boolean roll = ExileSkills.has(p, FieldcraftPerks.BREAKFALL);
        boolean tuck = ExileSkills.has(p, StancePerks.TUCK);
        if (roll && (!tuck || p.getKnownMovement().horizontalDistanceSqr() > 0.0001)) {
            FieldcraftPerks.breakfall(p, e);
        } else if (tuck) {
            StancePerks.tuck(p, e);
        } else return false;
        return true;
    }
}
