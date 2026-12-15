package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile.rules.boss.Tempered.Lodestar;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackRig.Act;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Lodestar, the Starborn Mossback Engine's one new move (#3380; the rule and its numbers are Exile Rules'
 * {@link Lodestar}). Its heart, star-fed since the Seal broke, lifts clear of the shell: for {@link Lodestar#TELL}
 * ticks two rings of starlight show on the floor, how far the heart sees and where its flare will land. Then for
 * {@link Lodestar#DRAW} ticks it draws in every player it can see, a thread of light from each to the heart, and when
 * the draw ends the heart flares on everyone within {@link Lodestar#RING} blocks.
 *
 * <p>The answer is a pier: a player with a solid block between them and the heart is not drawn at all
 * ({@link #sheltered}), so the piers the fight has you lead its burrow into are also the cover you break its sight
 * with, and each pier broken to rubble is cover lost. It needs no legs, so an Engine on its belly still does it.
 *
 * <p>It stands still and can be struck the whole time. It has no clip of its own yet: it plays the lift of
 * {@code shed_plates} (art owed, docs/bosses/05-mossback-engine.md § Starborn).
 */
final class MossbackLodestar {
    /** Starlight on the floor: the two rings of its tell. */
    static final DustParticleOptions STARLIGHT = new DustParticleOptions(new Vector3f(0.78F, 0.9F, 1.0F), 1.5F);
    /** How high over its feet the lifted heart hangs: where its sight is cast from. */
    private static final double HEART_HIGH = 2.2;
    /** How far above or below its feet the flare reaches. */
    private static final double FLARE_HIGH = 4.0;
    /** How far the flare throws whoever it catches. */
    private static final double THROW = 1.2;

    private final MossbackEngineEntity engine;
    private int in = Lodestar.FIRST;
    /** Ticks into the move, or -1 while none runs. */
    private int tick = -1;

    MossbackLodestar(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    boolean running() {
        return tick >= 0;
    }

    /** One tick nearer the next (counted with its other blows, while it is free). */
    void cool() {
        if (in > 0) in--;
    }

    /** Whether its next Lodestar is due: only the returned form has one. */
    boolean ready() {
        return engine.tempered() && tick < 0 && in <= 0;
    }

    /** The heart lifts: the rings show, then the draw, then the flare, as one wound-up blow. */
    void start(ServerLevel level) {
        in = Lodestar.EVERY;
        tick = 0;
        engine.getNavigation().stop();
        engine.act(Act.SHED_PLATES);
        Vec3 at = engine.position();
        MossbackRig.sound(level, at, "brake", 2.5F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3.0F, 0.5F);
        engine.windUp(Lodestar.TELL + Lodestar.DRAW, new Rings(at), () -> flare(level, at));
    }

    void stop() {
        tick = -1;
    }

    /** Every server tick: while the draw runs, each player the heart sees is drawn a step. */
    void tick(ServerLevel level) {
        if (tick < 0) return;
        if (!engine.isAlive() || !engine.windingUp()) { // called off (it fell, it reset): nothing flares
            tick = -1;
            return;
        }
        Vec3 heart = heart();
        if (tick % 4 == 0) level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 3, 0.3, 0.3, 0.3, 0.01);
        if (Lodestar.drawing(tick)) {
            if (tick % 20 == Lodestar.TELL % 20) {
                level.playSound(null, heart.x, heart.y, heart.z, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 3.0F, 1.6F);
            }
            for (Player p : engine.players(Lodestar.REACH + 2.0)) pull(level, p, tick % 3 == 0);
        }
        tick++;
    }

    /** Where the lifted heart hangs. */
    Vec3 heart() {
        return engine.position().add(0.0, HEART_HIGH, 0.0);
    }

    /** Whether a solid block stands between {@code body} and the heart: a pier, a wall, anything with a shape. */
    boolean sheltered(ServerLevel level, LivingEntity body) {
        Vec3 from = body.position().add(0.0, body.getBbHeight() * 0.6, 0.0);
        return level.clip(new ClipContext(from, heart(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body))
                .getType() == HitResult.Type.BLOCK;
    }

    /**
     * Draws {@code body} one tick toward the heart, across the floor, unless the heart cannot see it or it is out of
     * reach ({@link Lodestar#pull}); {@code show} threads the light from it to the heart. Returns the blocks drawn.
     */
    double pull(ServerLevel level, LivingEntity body, boolean show) {
        Vec3 heart = heart();
        double dx = heart.x - body.getX(), dz = heart.z - body.getZ();
        double distance = Math.hypot(dx, dz);
        if (distance > Lodestar.REACH) return 0.0;
        double speed = Lodestar.pull(distance, sheltered(level, body));
        if (speed <= 0.0) return 0.0;
        Vec3 was = body.getDeltaMovement();
        // Set, not added: a player's motion is the client's, so what the server holds would only pile up tick on tick.
        body.setDeltaMovement(dx / distance * speed, was.y, dz / distance * speed);
        body.hurtMarked = true; // sends the new motion to a player's client
        if (show) {
            Vec3 from = body.position().add(0.0, body.getBbHeight() * 0.6, 0.0);
            Vec3 to = heart.subtract(from);
            for (double t = 0.1; t < 1.0; t += 0.2) {
                Vec3 at = from.add(to.scale(t));
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        return speed;
    }

    /** The draw ends: the heart flares on everyone within the inner ring, cover or none, and throws them out. */
    private void flare(ServerLevel level, Vec3 at) {
        tick = -1;
        for (Player p : engine.players(Lodestar.RING + 2.0)) {
            Vec3 off = p.position().subtract(at);
            if (Lodestar.flared(Math.hypot(off.x, off.z)) && Math.abs(off.y) < FLARE_HIGH) {
                engine.strike(p, Lodestar.FLARE, off, THROW);
            }
        }
        Vec3 heart = at.add(0.0, HEART_HIGH, 0.0);
        level.sendParticles(ParticleTypes.FLASH, heart.x, heart.y, heart.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 80, 0.4, 0.4, 0.4, 0.35);
        BossImpact.shake(level, at, 24.0, 0.6F, 12);
        MossbackRig.sound(level, at, "slam", 2.5F, 1.4F);
    }

    /** The tell: the flare's ring, filling as the blow nears, and the edge of the heart's sight round it. */
    private record Rings(Vec3 at) implements GroundTell {
        private static final double SPACING = 1.6;

        @Override
        public void draw(ServerLevel level, double progress) {
            new GroundMark(at, Lodestar.RING, STARLIGHT).draw(level, progress);
            int points = (int) (Lodestar.REACH * Math.PI * 2.0 / SPACING);
            for (int i = 0; i < points; i++) {
                double a = i * Math.PI * 2.0 / points;
                double x = at.x + Math.cos(a) * Lodestar.REACH, z = at.z + Math.sin(a) * Lodestar.REACH;
                level.sendParticles(STARLIGHT, x, GroundTell.surface(level, x, at.y, z) + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }
}
