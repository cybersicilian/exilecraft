package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import tictim.paraglider.api.movement.Movement;

/**
 * Tailoring 70's Glider perk (#654): a paraglider with the perk rides the wind. Every half second the weather
 * engine's wind over the glider ({@link Sky#wind}) gives it a gust, so it drifts downwind with the storm and can ride a
 * front across a valley; without the perk the canopy holds its line. A tailwind drinker's glider is pushed the way it
 * faces as well (#1029), and a soaring drinker's glider rises on an updraft wherever the sky is open above it (#2704).
 * Paraglider only; loaded with it.
 */
public final class GliderGusts {
    static final String PERK = "tailoring.glider";
    /** Ticks between gusts. */
    static final int EVERY = 10;
    /** A gust's push, as a share of the wind's speed for each tick since the last gust. */
    static final double SHARE = 0.25;
    /** The fastest a gust carries a glider across the ground, in blocks a tick (about a sprint and a half). */
    static final double TOP_SPEED = 0.45;
    /** The tailwind draught's push each tick, in blocks a tick, the way the glider faces. */
    static final double TAILWIND_PUSH = 0.01;
    /**
     * The soaring draught's lift: a glider under open sky is given this climb (blocks a tick) at each gust, about what an
     * island's rim updraft gives it, so it gains a block or two every half second.
     */
    static final double SOAR_LIFT = 0.45;

    private GliderGusts() {}

    public static void init(IEventBus game) {
        com.cybersicilian.exile_core.skills.GlidePerks.gliders(p -> Movement.get(p).state().paragliding());
        com.cybersicilian.exile_core.skills.GlidePerks.updrafts(p -> {
            var wind = tictim.paraglider.wind.Wind.of(p.level());
            if (wind == null) return pos -> 0;
            wind.placeAround(p);
            return pos -> tictim.paraglider.wind.Wind.getWindAbove(p.level(), new net.minecraft.world.phys.AABB(pos));
        });
        game.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 0) gust(p);
        });
    }

    static void gust(ServerPlayer p) {
        if (!Movement.get(p).state().paragliding()) return;
        if (com.cybersicilian.exile_core.alchemy.MotionVerbs.tailwind(p)) tailwind(p);
        if (com.cybersicilian.exile_core.alchemy.MotionVerbs.soaring(p)) soar(p);
        if (!ExileSkills.has(p, PERK)) return;
        Vec3 wind = Sky.wind(p.level(), p.blockPosition());
        if (wind.horizontalDistanceSqr() < 1.0E-6) return;
        Vec3 v = p.getDeltaMovement();
        Vec3 h = new Vec3(v.x, 0, v.z).add(wind.x * SHARE * EVERY, 0, wind.z * SHARE * EVERY);
        if (h.length() > TOP_SPEED) h = h.normalize().scale(Math.max(TOP_SPEED, new Vec3(v.x, 0, v.z).length()));
        p.setDeltaMovement(h.x, v.y, h.z);
        p.hurtMarked = true;   // the client owns its player's motion: send the gust
    }

    /** The soaring draught (#2704): a rising draft under the glider wherever nothing stands between it and the sky. */
    static boolean soar(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement();
        if (v.y >= SOAR_LIFT || !p.level().canSeeSky(p.blockPosition().above())) return false;
        p.setDeltaMovement(v.x, SOAR_LIFT, v.z);
        p.hurtMarked = true;
        return true;
    }

    /** The tailwind draught (#1029): a push the way the glider faces, up to {@link #TOP_SPEED}. */
    static void tailwind(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement();
        Vec3 h = new Vec3(v.x, 0, v.z).add(Vec3.directionFromRotation(0, p.getYRot()).scale(TAILWIND_PUSH * EVERY));
        if (h.length() > TOP_SPEED) h = h.normalize().scale(Math.max(TOP_SPEED, new Vec3(v.x, 0, v.z).length()));
        p.setDeltaMovement(h.x, v.y, h.z);
        p.hurtMarked = true;
    }
}
