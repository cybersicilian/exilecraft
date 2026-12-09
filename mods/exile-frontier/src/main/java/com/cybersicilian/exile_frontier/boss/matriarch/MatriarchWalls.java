package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The Splinter Matriarch on the walls and ceiling of her hollow (Ian, 2026-12-03: "climb on walls and the ceiling,
 * and be properly rotated, legs properly positioned"). After she is Dropped she scrambles to the nearest wall, and
 * with no strand left to ride she lives on the walls and ceiling: she crawls to a perch about ten blocks from her
 * target with a clear view of it, never out of her pounce's reach (4 to 14 blocks, #2085: on open ground a far post is
 * no perch, and she fights from the floor), dwells there 80 to 140 ticks while she spits, webs, lays and pounces
 * ({@link MatriarchStrikes}), then moves on. With a strand standing again she goes back up to her web from the wall.
 *
 * <p>The players' answer is the wall's version of snapping her strand: 8% of her health dealt within three seconds
 * while she clings breaks her grip, and she falls onto her back (Dropped), unless she was Dropped in the last 300
 * ticks.
 *
 * <p>Her surface is synced in her pose bits; her body turns to it ({@link #turn}, {@link #footing}: her
 * {@code BodyTurn}), easing over {@link #TURN_TICKS} on the client, and her hitboxes turn with her on the server.
 */
final class MatriarchWalls implements SurfaceCrawl.Climber {
    /** Her grip breaks at this share of her health dealt within {@link #GRIP_WINDOW} ticks while she clings. */
    static final float GRIP_BREAK = 0.08F;
    static final int GRIP_WINDOW = 60;
    private static final int DWELL_MIN = 80, DWELL_MAX = 140;
    /** How long the model takes to turn onto a new surface. */
    private static final float TURN_TICKS = 6.0F;
    /** Blocks a tick she crawls on a wall or ceiling. */
    private static final double SPEED = 0.2;

    private final SplinterMatriarchEntity her;
    private final SurfaceCrawl crawl;
    private int dwell;
    private float gripTaken;
    private int gripSince = -GRIP_WINDOW;
    /** When she may next look for a perch: the rays are not cast every tick she stands on an open floor. */
    private int nextLook;

    /** Client: the surface being turned to, where the turn set out from, and when. */
    private Direction shown = Direction.UP;
    private final Quaternionf turnFrom = new Quaternionf();
    private Vec3 footFrom = Vec3.ZERO;
    private float turnedAt = -100.0F;

    MatriarchWalls(SplinterMatriarchEntity her) {
        this.her = her;
        this.crawl = new SurfaceCrawl(her, this);
    }

    // ---- the climber her crawl moves ----

    /** Her surface, from her synced pose bits 3 to 5 (0 standing; else the face's 3D index plus one). */
    @Override
    public Direction surface() {
        int face = her.getEntityData().get(SplinterMatriarchEntity.POSE_BITS) >> 2 & 7;
        return face == 0 ? Direction.UP : Direction.from3DDataValue(face - 1);
    }

    @Override
    public void setSurface(Direction face) {
        int bits = face == Direction.UP ? 0 : face.get3DDataValue() + 1;
        byte pose = her.getEntityData().get(SplinterMatriarchEntity.POSE_BITS);
        her.getEntityData().set(SplinterMatriarchEntity.POSE_BITS, (byte) (pose & 3 | bits << 2));
    }

    @Override
    public void head(Vec3 dir) {
        float yaw = Surface.yaw(surface(), dir);
        if (Float.isNaN(yaw)) return;
        her.setYRot(yaw);
        her.setYBodyRot(yaw);
        her.setYHeadRot(yaw);
    }

    @Override
    public double crawlSpeed() {
        return SPEED;
    }

    boolean clinging() {
        return crawl.clinging();
    }

    /** Turns her on her surface to face {@code at} (her heading on the wall's plane). */
    void face(Vec3 at) {
        Vec3 n = Surface.normal(surface());
        head(Surface.flatten(at.subtract(Surface.centre(her)), n));
    }

    /** She lets go of her wall or ceiling (a leap, her web, her grip broken): upright, and gravity has her. */
    void letGo() {
        crawl.crawlTo(null);
        if (crawl.clinging()) crawl.letGo();
    }

    // ---- server: her life on the walls ----

    /** Sets out for a wall or ceiling perch near her target. False when the place has none (an open field). */
    boolean scramble() {
        if (her.tickCount < nextLook) return false;
        nextLook = her.tickCount + 40;
        LivingEntity target = her.getTarget();
        Vec3 centre = her.web().centre();
        SurfaceCrawl.Perch perch = crawl.findPerch(target, centre != null ? centre : her.position(), her.getRandom(),
                MatriarchStrikes.POUNCE_MIN, MatriarchStrikes.POUNCE_MAX);
        if (perch == null) return false;
        crawl.crawlTo(perch);
        dwell = Mth.nextInt(her.getRandom(), DWELL_MIN, DWELL_MAX);
        return true;
    }

    /**
     * A tick of her wall life ({@code hold}: a tell is winding, so she keeps still): WALL while she stays on it or
     * makes for it, CLIMB when she goes back up to her web, FLOOR when she has fallen or can't get there.
     */
    Mode tick(ServerLevel level, boolean hold) {
        crawl.tick();
        if (!crawl.clinging()) {
            // Still on the floor, making for the wall's foot; or fallen off it.
            if (crawl.goal() == null) return Mode.FLOOR;
            if (!hold) crawl.tickFloor();
            her.pose(false, !hold);
            return crawl.stuck() ? Mode.FLOOR : Mode.WALL;
        }
        crawl.travel(hold);
        if (!crawl.clinging()) return Mode.FLOOR; // her surface ended under her: she drops and fights on the floor
        boolean there = crawl.arrived() || crawl.stuck();
        her.pose(false, !hold && !there);
        if (there && !hold && outOfReach()) dwell = 0; // her target has left her pounce's reach: she moves (#2085)
        if (!there || hold || --dwell > 0) return Mode.WALL;
        if (her.web().anyWhole() && her.phase() < 2) { // in phase two she leaves a wall only by shattering
            letGo(); // up a silk line from here to the nearest strand
            return Mode.CLIMB;
        }
        nextLook = 0;
        if (scramble()) return Mode.WALL;
        if (outOfReach()) { // no wall near her target: she drops and fights from the floor (#2085)
            letGo();
            return Mode.FLOOR;
        }
        dwell = DWELL_MIN;
        return Mode.WALL;
    }

    /** Whether her target is out of her pounce's reach of where she clings. */
    private boolean outOfReach() {
        LivingEntity target = her.getTarget();
        if (target == null) return false;
        double d = Surface.centre(her).distanceTo(target.getEyePosition());
        return d < MatriarchStrikes.POUNCE_MIN || d > MatriarchStrikes.POUNCE_MAX;
    }

    /**
     * A blow on her ({@code amount}, after her own rules): true when it breaks her grip, which is 8% of her health
     * dealt within three seconds while she clings.
     */
    boolean gripBroken(float amount) {
        if (!crawl.clinging()) return false;
        if (her.tickCount - gripSince > GRIP_WINDOW) {
            gripSince = her.tickCount;
            gripTaken = 0.0F;
        }
        gripTaken += amount;
        return gripTaken >= her.getMaxHealth() * GRIP_BREAK;
    }

    // ---- her body's turn, both sides ----

    /** The turn that stands her model on her surface, eased onto a new one on the client. */
    Quaternionf turn(float partial) {
        if (!her.level().isClientSide) return Surface.rotation(surface());
        float t = blend(partial);
        return new Quaternionf(turnFrom).slerp(Surface.rotation(shown), t);
    }

    /** Where her turned body's feet stand, from her position: her box's side on the surface. */
    Vec3 footing(float partial) {
        if (!her.level().isClientSide) return Surface.footing(surface(), her.getBbWidth(), her.getBbHeight());
        float t = blend(partial);
        return footFrom.lerp(Surface.footing(shown, her.getBbWidth(), her.getBbHeight()), t);
    }

    /** How far the model has turned onto the surface it shows; a new surface starts a turn from where it is drawn. */
    private float blend(float partial) {
        float now = her.tickCount + partial;
        Direction face = surface();
        if (face != shown) {
            float t = eased(now);
            turnFrom.slerp(Surface.rotation(shown), t);
            footFrom = footFrom.lerp(Surface.footing(shown, her.getBbWidth(), her.getBbHeight()), t);
            shown = face;
            turnedAt = now;
        }
        return eased(now);
    }

    private float eased(float now) {
        float t = Mth.clamp((now - turnedAt) / TURN_TICKS, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
