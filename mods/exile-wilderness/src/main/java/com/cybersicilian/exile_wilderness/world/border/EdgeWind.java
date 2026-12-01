package com.cybersicilian.exile_wilderness.world.border;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The wind at a dimension's edge: a player past a disc border (DiscBorder) is blown back toward the centre, harder the
 * farther out, with a gust and its sound, instead of meeting vanilla's square wall. Vehicles are blown with their
 * riders. Spectators drift free. The border's own damage (through the disc distance) still applies to anyone who
 * lingers outside. The overworld has no disc border while the Boundary Seas are on: its edge is a sea that wraps
 * (world/sea/SeaWrap), so no wind blows there.
 */
public final class EdgeWind {
    /** Ticks between checks. */
    private static final int EVERY = 4;
    /** The push at the edge and its most, in blocks per tick. */
    private static final double PUSH = 0.35;
    private static final double MAX_PUSH = 1.2;

    private EdgeWind() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.tickCount % EVERY != 0) {
            return;
        }
        WorldBorder border = player.level().getWorldBorder();
        if (DiscBorder.of(border) == null) {
            return;
        }
        double past = -DiscBorder.inside(border, player.getX(), player.getZ());
        if (past <= 0) {
            return;
        }
        Entity moved = player.getRootVehicle();
        double dx = border.getCenterX() - player.getX();
        double dz = border.getCenterZ() - player.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1e-3) {
            return;
        }
        double push = Math.min(MAX_PUSH, PUSH + 0.05 * past);
        Vec3 v = moved.getDeltaMovement();
        moved.setDeltaMovement(v.x + dx / d * push, Math.max(v.y, 0.05), v.z + dz / d * push);
        moved.hurtMarked = true;
        if (player.tickCount % (EVERY * 5) == 0) {
            ServerLevel level = player.serverLevel();
            level.sendParticles(ParticleTypes.GUST, player.getX() - dx / d, player.getY() + 1, player.getZ() - dz / d,
                    1, 0.3, 0.3, 0.3, 0);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST,
                    SoundSource.AMBIENT, 0.6f, 0.8f + player.getRandom().nextFloat() * 0.3f);
        }
    }
}
