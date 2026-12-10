package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.body.Sickness;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Mercury and arsenic in the body (#981; docs/food-late.md § Act 7). Food from a polluted chunk carries a toxin load
 * ({@code exile_core:toxins}, stamped by {@code GrownWhere}, fishing and the stations); eating it adds that load to the
 * body's ({@link BodyData#metals}). At {@link Toxins.Body#sickensAt} metal poisoning sets in and stays while the body
 * holds that much; the body sheds one unit of each metal every {@link Toxins.Body#clearSeconds} on its own.
 *
 * <p>Activated charcoal is the cure: while a binder holds (the charcoal draught, registered by alchemy), what is eaten
 * passes through unabsorbed, the body's load clears and metal poisoning lifts.</p>
 */
public final class MetalLoad {
    static final Toxins.Body SPEC = Toxins.Body.DEFAULT;

    private static final List<Predicate<ServerPlayer>> BINDERS = new CopyOnWriteArrayList<>();

    /** While {@code holds}, metals eaten are bound (not absorbed) and the body's load clears (the charcoal draught). */
    public static void binder(Predicate<ServerPlayer> holds) { BINDERS.add(holds); }

    static boolean bound(ServerPlayer p) {
        for (Predicate<ServerPlayer> b : BINDERS) if (b.test(p)) return true;
        return false;
    }

    /** A meal's load reaches the body; returns whether any was absorbed. */
    public static boolean eat(ServerPlayer p, Toxins.Load load) {
        if (load.clean() || p.isCreative() || bound(p)) return false;
        BodyData d = ExileBody.data(p);
        d.metals = d.metals.plus(load);
        if (SPEC.sickens(d.metals)) ExileBody.sicken(p, Sickness.METAL_POISONING);
        return true;
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !p.isAlive()) return;
        BodyData d = ExileBody.data(p);
        if (bound(p)) {
            d.metals = Toxins.Load.NONE;
            ExileBody.cure(p, Sickness.Cure.CHARCOAL_DRAUGHT);
            return;
        }
        if (d.metals.clean()) return;
        if (p.tickCount % (20 * SPEC.clearSeconds()) == 0) d.metals = d.metals.less(1);
        // the sickness wears off on the body's clock, but sets in again while the metals are still there
        if (SPEC.sickens(d.metals) && !d.sicknesses.active(Sickness.METAL_POISONING)) ExileBody.sicken(p, Sickness.METAL_POISONING);
    }
}
