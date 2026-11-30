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
 * front across a valley; without the perk the canopy holds its line. Paraglider only; loaded with it.
 */
public final class GliderGusts {
    static final String PERK = "tailoring.glider";
    /** Ticks between gusts. */
    static final int EVERY = 10;
    /** A gust's push, as a share of the wind's speed for each tick since the last gust. */
    static final double SHARE = 0.25;
    /** The fastest a gust carries a glider across the ground, in blocks a tick (about a sprint and a half). */
    static final double TOP_SPEED = 0.45;

    private GliderGusts() {}

    public static void init(IEventBus game) {
        game.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 0) gust(p);
        });
    }

    static void gust(ServerPlayer p) {
        if (!Movement.get(p).state().paragliding() || !ExileSkills.has(p, PERK)) return;
        Vec3 wind = Sky.wind(p.level(), p.blockPosition());
        if (wind.horizontalDistanceSqr() < 1.0E-6) return;
        Vec3 v = p.getDeltaMovement();
        Vec3 h = new Vec3(v.x, 0, v.z).add(wind.x * SHARE * EVERY, 0, wind.z * SHARE * EVERY);
        if (h.length() > TOP_SPEED) h = h.normalize().scale(Math.max(TOP_SPEED, new Vec3(v.x, 0, v.z).length()));
        p.setDeltaMovement(h.x, v.y, h.z);
        p.hurtMarked = true;   // the client owns its player's motion: send the gust
    }
}
