package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.ooze.OozeInside.Face;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Regent's gel corks (docs/bosses/02-ooze-regent.md § Adds): popped off its top tier during a gape, two in phase
 * one and three in phase two ({@link OozeCycle}), never more than {@link #MOST} alive ({@link #MOST_BIG} with eight
 * players or more). Each tumbles {@link #ARC} ticks through the air (the pop is heard where it leaves the top), lands
 * beside an open face, and hops to seat on it ({@link GelCorkEntity}). One cork seats a face; a seated face lets nobody
 * in. Outside players and archers kill them before they seat.
 */
final class OozeCorks {
    /** Ticks a cork tumbles through the air from the top. */
    static final int ARC = 20;
    static final int MOST = 4, MOST_BIG = 6, BIG_GROUP = 8;
    /** Where it lands: this far out from the face, and up to this far to either side. */
    private static final double OUT = 2.5, SIDE = 2.0;
    /** A mob's air drag across the ground, a tick; how far {@link #ARC} ticks carry a unit of launch speed. */
    private static final double AIR = 0.91, CARRY = (1.0 - Math.pow(AIR, ARC)) / (1.0 - AIR);
    /** A launch up that comes down about {@link #ARC} ticks later under a mob's gravity and drag. */
    private static final double UP = 0.75;

    private final OozeRegentEntity regent;

    OozeCorks(OozeRegentEntity regent) {
        this.regent = regent;
    }

    /** Its corks alive in the arena. */
    List<GelCorkEntity> alive() {
        double r = regent.rim() + 8.0;
        return regent.level().getEntitiesOfClass(GelCorkEntity.class, regent.getBoundingBox().inflate(r, 12.0, r),
                c -> c.isAlive() && c.servedBy(regent));
    }

    /** How many more may be alive now. */
    int room() {
        int most = regent.players(OozeRegentEntity.PRESENT).size() >= BIG_GROUP ? MOST_BIG : MOST;
        return Math.max(0, most - alive().size());
    }

    /** Pops up to {@code count} corks off its top, each landing beside one of the open faces (in turn). */
    void pop(ServerLevel level, int count) {
        int n = Math.min(count, room());
        List<Face> open = java.util.Arrays.stream(Face.values()).filter(regent.inside()::isOpen).toList();
        Vec3 top = regent.position().add(0.0, OozeInside.HIGH + 0.4, 0.0);
        for (int i = 0; i < n; i++) {
            GelCorkEntity cork = OozeRegistry.GEL_CORK.get().create(level);
            if (cork == null) return;
            Face face = open.isEmpty() ? Face.FRONT : open.get(i % open.size());
            Vec3 at = landing(face, i);
            cork.moveTo(top.x, top.y, top.z, regent.getYRot(), 0.0F);
            cork.setDeltaMovement((at.x - top.x) / CARRY, UP, (at.z - top.z) / CARRY);
            cork.bind(regent);
            level.addFreshEntity(cork);
            cork.popped();
        }
        if (n > 0) OozeRig.sound(level, top, "cork_pop", 1.2F, 1.1F);
    }

    /** Beside {@code face}, out from it, the {@code nth} cork to one side and the next to the other. */
    private Vec3 landing(Face face, int nth) {
        Vec3 spot = regent.inside().faceAt(face);
        Vec3 out = new Vec3(spot.x - regent.getX(), 0.0, spot.z - regent.getZ()).normalize();
        Vec3 across = new Vec3(-out.z, 0.0, out.x).scale((nth % 2 == 0 ? 1 : -1) * SIDE * (0.5 + regent.getRandom().nextDouble() * 0.5));
        return spot.add(out.scale(OUT)).add(across);
    }

    /** The open face nearest {@code from} that no cork sits on, or null. */
    @Nullable Face freeFace(Vec3 from) {
        List<GelCorkEntity> corks = alive();
        return java.util.Arrays.stream(Face.values())
                .filter(f -> regent.inside().isOpen(f) && corks.stream().noneMatch(c -> c.seat() == f))
                .min(Comparator.comparingDouble(f -> regent.inside().faceAt(f).distanceToSqr(from)))
                .orElse(null);
    }

    /** Whether a cork sits on {@code face}: nobody may walk in there. */
    boolean corked(Face face) {
        return alive().stream().anyMatch(c -> c.seat() == face);
    }

    /** Its Regent fell: the corks turn harmless. */
    void pacify() {
        alive().forEach(GelCorkEntity::pacify);
    }

    /** Its Regent reset or left: the corks melt away. */
    void dissolve(ServerLevel level) {
        alive().forEach(c -> c.dissolve(level));
    }
}
