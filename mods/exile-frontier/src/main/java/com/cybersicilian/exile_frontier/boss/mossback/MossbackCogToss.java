package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.boss.mossback.MossbackRig.Act;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Cog Toss (docs/bosses/05-mossback-engine.md § Attacks): every {@link #EVERY} ticks, never during a burrow, the
 * Engine dips its head toward a player more than {@link #MIN_RANGE} blocks off. A cog rises onto its plough with a
 * clank heard across the arena ({@code cog_toss}, {@link MossbackRig#TOSS_RELEASE} ticks), then it flicks it: a
 * {@link MossbackCog} hops along the floor at them, twice, and rolls on to the wall.
 * <ul>
 *   <li>Phase 1: one cog. Phase 2 on: two, {@link #SPREAD} degrees apart (step out between them or past them); with
 *   eight or more players, three.</li>
 *   <li>Its tell is the clank and the cog on the scoop, then the cog's own flight: at {@link MossbackCog#SPEED} a tick
 *   it needs at least {@link #TELL} ticks from the clank to reach anyone it may pick.</li>
 * </ul>
 */
final class MossbackCogToss {
    static final int EVERY = 100;
    static final double MIN_RANGE = 8.0;
    static final float SPREAD = 20.0F;
    /** The cog's weight of its attack damage (the burrow's 40% is 1): 15%. */
    static final float COG = 0.375F;
    /** From the clank to the nearest a cog can reach anyone it picks. */
    static final int TELL = MossbackRig.TOSS_RELEASE + (int) Math.floor(MIN_RANGE / MossbackCog.SPEED);
    private static final int EIGHT = 8;

    private final MossbackEngineEntity engine;
    private int tossIn = 70;

    MossbackCogToss(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    /** One tick of its clock; true when it started a toss. Called only while the Engine starts attacks. */
    boolean tick(ServerLevel level, List<Player> players) {
        if (--tossIn > 0) return false;
        Player target = target(players);
        if (target == null || !engine.director().admit(target.getUUID(), level.getGameTime(), TELL)) return false;
        toss(level, target.position());
        return true;
    }

    /** The farthest player beyond {@link #MIN_RANGE} not in grace. */
    private @Nullable Player target(List<Player> players) {
        long now = engine.level().getGameTime();
        return players.stream()
                .filter(p -> p.distanceTo(engine) > MIN_RANGE && !engine.director().inGrace(p.getUUID(), now))
                .max(Comparator.comparingDouble(p -> p.distanceToSqr(engine))).orElse(null);
    }

    /** Dips toward {@code at} and, after the clank, flicks its cogs there. */
    void toss(ServerLevel level, Vec3 at) {
        tossIn = EVERY;
        int count = engine.phase() < 2 ? 1 : engine.players(MossbackEngineEntity.PRESENT).size() >= EIGHT ? 3 : 2;
        engine.getNavigation().stop();
        engine.face(at);
        engine.act(count == 1 ? Act.COG_TOSS : Act.COG_TOSS_TWO);
        MossbackRig.sound(level, engine.position(), "cog_toss", 3.0F, 1.0F);
        engine.windUp(MossbackRig.TOSS_RELEASE, () -> release(level, at, count));
    }

    private void release(ServerLevel level, Vec3 at, int count) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, engine.getYRot());
        Vec3 scoop = engine.position().add(ahead.scale(3.5)).add(0.0, 0.6, 0.0);
        float aim = (float) Math.toDegrees(Math.atan2(-(at.x - scoop.x), at.z - scoop.z));
        for (int i = 0; i < count; i++) {
            float yaw = aim + (i - (count - 1) / 2.0F) * SPREAD;
            MossbackCog.flick(level, engine, scoop, Vec3.directionFromRotation(0.0F, yaw));
        }
        level.sendParticles(MossbackRig.fx(MossbackRig.P_SPARK), scoop.x, scoop.y + 0.5, scoop.z, 8, 0.3, 0.2, 0.3, 0.1);
    }
}
