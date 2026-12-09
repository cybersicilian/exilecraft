package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale Orrery's death (Ian, 2026-12-03: every boss its own end), on its {@code death} clip's clock (5 s, held):
 * its gears jam and grind, the ring stuttering open and shut in jolts, each harder; it sags still in the air while its
 * planets fall out of orbit one by one and thud into the ground; at 2.5 s it drops, tipping onto its side, and crashes
 * at 3.75 s, its slabs torn off and thrown about the wreck; and then the storm breaks and the rain stops
 * over the wreck ({@link Sky#clearStorms}, where weather is local). Server side, from its death beats.
 */
final class OrreryDeath {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** Its body stays this long: the death clip (5 s). */
    static final int TICKS = 100;
    /** The jam's jolts, on the clip's keys (0.3 to 1.2 s). */
    private static final int[] JOLTS = {6, 9, 12, 16, 20, 24};
    /** Its planets fall, one and then the other. */
    private static final int[] PLANETS_FALL = {30, 40};
    /** It drops from here (2.5 s) and crashes (3.75 s); the storm breaks. */
    private static final int DROP = 50;
    private static final int CRASH = 75;
    private static final int BREAK = 88;

    private final GaleOrreryEntity orrery;
    private double fromY;
    private Vec3 floor = Vec3.ZERO;

    OrreryDeath(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** Server, every tick of its death ({@code t} from 1). */
    void beat(ServerLevel level, int t) {
        orrery.setDeltaMovement(Vec3.ZERO);
        Vec3 heart = orrery.position().add(0.0, 2.25, 0.0);
        for (int i = 0; i < JOLTS.length; i++) {
            if (t != JOLTS[i]) continue;
            float hard = (i + 1) / (float) JOLTS.length;
            level.playSound(null, heart.x, heart.y, heart.z, SoundEvents.GRINDSTONE_USE, SoundSource.HOSTILE, 2.5F,
                    0.5F + 0.1F * i);
            level.sendParticles(FX.get("filings"), heart.x, heart.y, heart.z, 6 + 2 * i, 0.8, 0.6, 0.8, 0.15);
            level.sendParticles(FX.get("cog"), heart.x, heart.y, heart.z, 1 + i / 2, 0.6, 0.4, 0.6, 0.1);
            BossImpact.shake(level, heart, 16.0, 0.1F + 0.15F * hard, 6);
        }
        if (t == 1) level.playSound(null, heart.x, heart.y, heart.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 4.0F,
                0.5F);
        for (int at : PLANETS_FALL) {
            if (t == at) orrery.planets().fallOne();
        }
        if (t == DROP) {
            fromY = orrery.getY();
            HitResult hit = level.clip(new ClipContext(orrery.position(), orrery.position().subtract(0.0, 40.0, 0.0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, orrery));
            floor = hit.getType() == HitResult.Type.MISS ? orrery.position().subtract(0.0, 6.0, 0.0) : hit.getLocation();
            level.playSound(null, heart.x, heart.y, heart.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
        }
        if (t > DROP && t <= CRASH) { // it falls, tipping over (the clip), its feet a touch under the floor at the end
            double u = (t - DROP) / (double) (CRASH - DROP);
            orrery.setPos(orrery.getX(), Mth.lerp(u * u, fromY, floor.y - 0.5), orrery.getZ());
        }
        if (t == CRASH) crash(level);
        if (t == BREAK) breakStorm(level);
    }

    private void crash(ServerLevel level) {
        Vec3 at = new Vec3(orrery.getX(), floor.y, orrery.getZ());
        BossImpact.shake(level, at, 40.0, 0.9F, 30);
        BossImpact.burst(level, "gale_orrery", orrery.getBoundingBox(), 10);
        level.sendParticles(FX.get("stormcloud"), at.x, at.y + 0.3, at.z, 40, 2.0, 0.2, 2.0, 0.08);
        level.sendParticles(FX.get("cog"), at.x, at.y + 1.0, at.z, 24, 1.5, 0.8, 1.5, 0.25);
        level.sendParticles(FX.get("filings"), at.x, at.y + 0.6, at.z, 40, 1.8, 0.4, 1.8, 0.2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3.0F, 0.4F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 3.0F, 0.7F);
    }

    /**
     * The storm breaks: a last roll of thunder, the clouds of its glass blown up and away, and the rain stops over the
     * wreck. Only where weather is local (Weather2, a level's own): vanilla's one storm covers the whole world, and its
     * death is no reason to stop everyone's rain, so there the storm only breaks in its clouds and thunder (#2167).
     */
    private void breakStorm(ServerLevel level) {
        Vec3 at = orrery.position().add(0.0, 1.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 6.0F, 0.5F);
        for (int i = 0; i < 16; i++) {
            double a = i * Mth.TWO_PI / 16;
            level.sendParticles(FX.get("stormcloud"), at.x, at.y, at.z, 0, Math.cos(a) * 0.4, 0.5, Math.sin(a) * 0.4, 0.6);
        }
        if (Sky.local(level)) Sky.clearStorms(level, orrery.blockPosition());
    }

    /** Its end: what is left of the wreck goes, in a last spill of filings. */
    void end(ServerLevel level) {
        Vec3 at = orrery.position().add(0.0, 0.5, 0.0);
        level.sendParticles(FX.get("filings"), at.x, at.y, at.z, 30, 1.5, 0.4, 1.5, 0.1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 1.5F, 0.6F);
    }
}
