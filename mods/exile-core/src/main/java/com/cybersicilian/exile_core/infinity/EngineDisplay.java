package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Broadcast from the formed master, so the client never guesses whether a supply line is live. */
final class EngineDisplay {
    private EngineDisplay() {}

    static void pulse(FormedMachine machine, ServerLevel level, int load, long now) {
        Vec3 center = Vec3.atCenterOf(machine.controllerPos()).add(0, 1.5 + 0.12 * Math.sin(now / 10.0), 0);
        level.sendParticles(ParticleTypes.SQUID_INK, center.x, center.y, center.z, 5, 0.09, 0.09, 0.09, 0);
        double angle = now * 0.09;
        for (int n = 0; n < 8; n++) {
            double phase = angle + n * Math.PI / 4;
            double radius = 1.4 + 0.025 * load;
            level.sendParticles(ParticleTypes.END_ROD, center.x + radius * Math.cos(phase),
                    center.y + 0.5 * Math.sin(phase * 2), center.z + radius * Math.sin(phase), 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.PORTAL, center.x, center.y, center.z, load / 2, 0.2, 0.2, 0.2, 0.25);
        for (var socket : machine.layout().cellsOf("service")) {
            var pos = machine.worldPos(socket);
            level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                    2, 0.25, 0.1, 0.25, 0.01);
        }
    }

    static void fault(FormedMachine machine, ServerLevel level) {
        var center = machine.controllerPos();
        level.sendParticles(ParticleTypes.SMOKE, center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5,
                8, 0.2, 0.1, 0.2, 0.03);
    }
}
