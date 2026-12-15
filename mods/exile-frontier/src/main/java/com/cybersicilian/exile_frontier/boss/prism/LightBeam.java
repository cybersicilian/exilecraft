package com.cybersicilian.exile_frontier.boss.prism;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The beam rules of the Prism (docs/bosses/19-prism-choir.md, "Beam rules"), as a pure trace over the level: a 1-block
 * ray from its source toward a point; a pane met front-on sends it along the pane's facing (Prism mirrors aim, they
 * don't bounce), at the pane's centre height; a pane's back, a pedestal, a shard or any solid block stops it; it
 * reflects {@link #MOST_REFLECTIONS} times at most; it stops at the first player it meets (a player in Adrenaline's
 * burst roll is passed through, #3454). A reflection by a pane that
 * faces the beam's source sends it back into the source: <b>returned</b>.
 *
 * <p>No state: the Choir traces every tick it holds a beam, and to draw a mirror's path through a tell.
 */
public final class LightBeam {
    /** How a trace ended. */
    public enum End { RETURNED, PLAYER, STOPPED, SPENT }

    /** A traced beam: its points (source, each pane, end), how it ended, the player it struck, the panes it met. */
    public record Trace(List<Vec3> points, End end, @Nullable Player player, List<BlockPos> panes) {
        public @Nullable BlockPos firstPane() {
            return panes.isEmpty() ? null : panes.get(0);
        }
    }

    static final int MOST_REFLECTIONS = 3;
    /** How far one leg may run: across the Belfry and then some. */
    static final double REACH = 56.0;
    static final double STEP = 0.25;
    /** A pane is 2 blocks wide: half a width either side of its centre line. */
    static final double HALF_PANE = 1.0;
    /** The pane's centre over its pedestal's base: the height a reflected beam runs at. */
    public static final double PANE_UP = 1.5;
    /** A source within this far of a reflected beam's line, ahead of it, is where it goes back to. */
    static final double RETURN_SLACK = 1.25;

    private LightBeam() {
    }

    /**
     * Traces a beam from {@code source} toward {@code toward}. {@code home} is the point a returned beam goes back into
     * (the singer: a bell, the heart); {@code mirrorY} the y of the Belfry's mirror blocks, whose panes the beam meets
     * {@link #PANE_UP} over them.
     */
    public static Trace trace(Level level, Vec3 source, Vec3 toward, Vec3 home, int mirrorY) {
        List<Vec3> points = new ArrayList<>();
        List<BlockPos> panes = new ArrayList<>();
        points.add(source);
        Vec3 at = source;
        Vec3 dir = toward.subtract(source).normalize();
        BlockPos last = null;
        for (int leg = 0; leg <= MOST_REFLECTIONS; leg++) {
            for (double run = STEP; run < REACH; run += STEP) {
                Vec3 p = at.add(dir.scale(run));
                BlockPos mirrorPos = BlockPos.containing(p.x, mirrorY, p.z);
                BlockState mirror = level.getBlockState(mirrorPos);
                if (mirror.getBlock() instanceof ChoirMirrorBlock && !mirrorPos.equals(last) && inPane(p, mirrorPos, mirrorY)) {
                    Vec3 face = ChoirMirrorBlock.facing(mirror.getValue(ChoirMirrorBlock.BEARING));
                    Vec3 centre = Vec3.atBottomCenterOf(mirrorPos).add(0.0, PANE_UP, 0.0);
                    points.add(centre);
                    panes.add(mirrorPos);
                    if (mirror.getValue(ChoirMirrorBlock.FOGGED)) { // an echo bell's fog: the pane drinks the beam
                        return new Trace(points, End.STOPPED, null, panes);
                    }
                    if (flat(dir).dot(face) >= 0.0 || leg == MOST_REFLECTIONS) {
                        return new Trace(points, leg == MOST_REFLECTIONS ? End.SPENT : End.STOPPED, null, panes);
                    }
                    if (backInto(centre, face, home)) {
                        points.add(home);
                        return new Trace(points, End.RETURNED, null, panes);
                    }
                    at = centre;
                    dir = face;
                    last = mirrorPos;
                    break;
                }
                Player hit = playerAt(level, p);
                if (hit != null) {
                    points.add(p);
                    return new Trace(points, End.PLAYER, hit, panes);
                }
                BlockPos block = BlockPos.containing(p);
                if (stops(level, block)) {
                    points.add(p);
                    return new Trace(points, End.STOPPED, null, panes);
                }
                if (run + STEP >= REACH) {
                    points.add(p);
                    return new Trace(points, End.SPENT, null, panes);
                }
            }
        }
        return new Trace(points, End.SPENT, null, panes);
    }

    /** Where a pane is: within a pane's half width of the mirror's centre, at the pane's height (1 block of it). */
    private static boolean inPane(Vec3 p, BlockPos mirror, int mirrorY) {
        double dx = p.x - (mirror.getX() + 0.5), dz = p.z - (mirror.getZ() + 0.5);
        double dy = p.y - (mirrorY + PANE_UP);
        return dx * dx + dz * dz <= HALF_PANE * HALF_PANE && Math.abs(dy) <= 1.0;
    }

    /** Whether a beam leaving {@code centre} along {@code face} runs back into {@code home}. */
    static boolean backInto(Vec3 centre, Vec3 face, Vec3 home) {
        // In blocks, not as a direction: the slack is a distance off the reflected line (#3454: it was measured on a
        // unit vector, so any pane turned less than a quarter off home returned the beam).
        Vec3 to = new Vec3(home.x - centre.x, 0.0, home.z - centre.z);
        double along = to.dot(face);
        if (along <= 0.0) return false;
        Vec3 off = to.subtract(face.scale(along));
        return off.length() <= RETURN_SLACK;
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0.0, v.z);
        return f.lengthSqr() < 1.0E-9 ? f : f.normalize();
    }

    private static @Nullable Player playerAt(Level level, Vec3 p) {
        AABB box = new AABB(p, p).inflate(0.5);
        // A player in Adrenaline's burst roll is not there for the light: the beam passes through them (#3454).
        for (Player player : level.getEntitiesOfClass(Player.class, box, pl -> !pl.isSpectator() && !pl.isCreative()
                && pl.isAlive() && !com.cybersicilian.exile_core.adrenaline.Adrenaline.bursting(pl))) {
            return player;
        }
        return null;
    }

    /** A solid block, a fallen shard, or a mirror's pedestal stops a beam. */
    private static boolean stops(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() == PrismRegistry.PRISM_SHARD.get()) return true;
        return !state.getCollisionShape(level, pos).isEmpty();
    }
}
