package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Slag Regent's Flue Barrage (Ian, 2026-12-03: "The slag regent should lob jets of fire from its pipe organ"): its
 * organ, the crown of five flue stacks behind its head, lobs a jet of fire from every stack that draws.
 *
 * <p>It plants its feet and hunches so the crown leans toward the court, and a ring is marked on the floor for every
 * jet from the cue, filling out to its edge as that jet comes down: the first round where each player stands, and any
 * more on the same player round them (to either side, then behind and before), so a way out always runs between the
 * rings. The stacks fire in a run from its right to its left ({@link #RUN}, the organ's own run), {@link #STEP} ticks
 * apart from {@link #FIRST}, each jet ({@link FlueJetProjectile}) flying a fixed arc onto its ring. The draught decides
 * how many: <b>a choked stack cannot fire</b>, so every damper shut is one jet fewer, and one shut while the Regent
 * draws breath takes that stack's jet (and its ring) out of the barrage. Guttering, it fires none. It stands its
 * ground for the whole clip, the window to hit it.
 */
final class RegentOrgan {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "organ_barrage";
    /**
     * Ticks from the cue (the clip's frames at 20 a second, boss_drafts/slag_regent_barrage.py): the first stack fires,
     * the next one this many ticks after each, and the clip ends.
     */
    static final int FIRST = 18;
    static final int STEP = 3;
    static final int LENGTH = 50;
    /** Ticks between barrages, before the shed and after it. */
    private static final int PERIOD = 200;
    private static final int PERIOD_SHED = 140;
    /** It lobs at players this near it, seen from above, and not far above or below it. */
    static final double RANGE = 24.0;
    private static final double REACH_UP = 6.0;
    /** A second jet at the same player comes down this far from where they stood. */
    static final double SPREAD = 4.5;
    /** Round each further jet on one player, in degrees from the line out from the Regent: aside, aside, behind, before. */
    private static final double[] AROUND = {90.0, -90.0, 0.0, 180.0};
    /** A jet's share of the maul slam's damage: about a fifth of an on-band player's health, the slam's 35%. */
    private static final float DAMAGE = 0.55F;
    /** It never marks a ring nearer its leash than this. */
    private static final double LEASH_MARGIN = 1.0;
    /** The run, its right to its left, as crown flap indices (outer flues 0-3 are flue_1 to flue_4, the centre 4). */
    static final int[] RUN = {2, 0, 4, 1, 3};
    private static final int CENTRE = 4;
    /**
     * Each stack's mouth on its firing frame, in {@link #RUN} order: model pixels in the model file's axes (x its left,
     * y up, -z its front), as printed by slag_regent_barrage.py --bake.
     */
    private static final double[][] MOUTHS = {
            {-15.00, 66.72, -8.98}, // flue_3
            {-9.00, 72.07, -8.60}, // flue_1
            {0.00, 78.41, -8.27}, // flue_centre
            {9.00, 72.08, -8.53}, // flue_2
            {15.00, 66.73, -8.94}, // flue_4
    };

    /** One jet planned at the cue: its stack's place in the run and the floor it comes down on. */
    private record Jet(int slot, Vec3 mark, int flight) {
        int fires() {
            return FIRST + slot * STEP;
        }

        int lands() {
            return fires() + flight;
        }
    }

    private final SlagRegentEntity regent;
    private final BossArena arena;
    private int timer;
    private long startedAt = Long.MIN_VALUE / 2;

    RegentOrgan(SlagRegentEntity regent, BossArena arena) {
        this.regent = regent;
        this.arena = arena;
    }

    /** Whether a barrage is playing (its other moves hold off, so no other clip cuts it short). */
    boolean busy(long now) {
        return now - startedAt < LENGTH;
    }

    private int period() {
        return regent.phase() >= 2 ? PERIOD_SHED : PERIOD;
    }

    /** Server, each tick of the fight: once a barrage is due, it starts one as soon as it may. */
    void tick(ServerLevel level, LivingEntity target) {
        if (busy(level.getGameTime()) || ++timer < period()) return;
        timer = period();
        if (start(level, target)) timer = 0;
    }

    /** Makes the next barrage due now, for its GameTest. */
    void due() {
        timer = PERIOD;
    }

    /** Whether the stack at crown flap {@code stack} draws, and so can fire: the centre draws while any outer one does. */
    private boolean draws(int stack) {
        return stack == CENTRE ? regent.drawing() > 0 : regent.draws(stack);
    }

    /**
     * Turns on {@code target}, hunches and marks a ring for every stack that draws, unless the Regent is busy, guttering
     * or off the floor, no stack draws, nobody is in reach or the attack director has no room for the tell.
     * Package-private for its GameTest.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (busy(now) || regent.windingUp() || regent.revealing() || regent.stands() || !regent.onGround()) return false;
        List<LivingEntity> marked = targets(level, target);
        if (marked.isEmpty()) return false;
        List<Jet> jets = plan(level, marked);
        if (jets.isEmpty()) return false;
        int last = jets.stream().mapToInt(Jet::lands).max().orElse(0);
        if (!regent.director.admit(null, now, last)) return false;
        float yaw = (float) (Mth.atan2(target.getZ() - regent.getZ(), target.getX() - regent.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        regent.setYRot(yaw);
        regent.setYHeadRot(yaw);
        regent.setYBodyRot(yaw); // the mouths below are read off this facing, held till the clip ends
        startedAt = now;
        regent.cue(SlagRegentEntity.ORGAN_CUE);
        for (Jet jet : jets) {
            FlueJetProjectile[] shot = {null};
            boolean[] dropped = {false};
            GroundMark ring = new GroundMark(jet.mark(), FlueJetProjectile.RADIUS, FX.get("slagfire"));
            // The ring shows until its jet comes down: gone if its stack never fired, or if cover stopped the jet.
            GroundTell tell = (lvl, progress) -> {
                if (!dropped[0] && (shot[0] == null || !shot[0].isRemoved())) ring.draw(lvl, progress);
            };
            regent.windup(jet.fires(), () -> {
                shot[0] = fire(level, jet);
                dropped[0] = shot[0] == null;
            });
            regent.windup(jet.lands(), tell, () -> {});
        }
        regent.windup(LENGTH, () -> {}); // it stands braced until the clip ends
        return true;
    }

    /** Who it lobs at: {@code target} first, then every other player in reach, nearest first. */
    private List<LivingEntity> targets(ServerLevel level, LivingEntity target) {
        List<LivingEntity> out = new ArrayList<>();
        if (inReach(target)) out.add(target);
        List<Player> players = new ArrayList<>(level.getEntitiesOfClass(Player.class,
                regent.getBoundingBox().inflate(RANGE, REACH_UP, RANGE),
                p -> p != target && !p.isCreative() && !p.isSpectator() && inReach(p)));
        players.sort(Comparator.comparingDouble(p -> p.distanceToSqr(regent)));
        out.addAll(players);
        return out;
    }

    private boolean inReach(LivingEntity e) {
        return e.isAlive() && Math.hypot(e.getX() - regent.getX(), e.getZ() - regent.getZ()) <= RANGE
                && Math.abs(e.getY() - regent.getY()) <= REACH_UP;
    }

    /**
     * A jet for each stack that draws, in the run's order, dealt round {@code marked} in turn: the first on each where
     * they stand, the next round them. A ring that would fall off the floor or past the leash is not marked.
     */
    private List<Jet> plan(ServerLevel level, List<LivingEntity> marked) {
        List<Jet> jets = new ArrayList<>();
        int dealt = 0;
        for (int slot = 0; slot < RUN.length; slot++) {
            if (!draws(RUN[slot])) continue;
            LivingEntity who = marked.get(dealt % marked.size());
            int round = dealt / marked.size();
            dealt++;
            if (round > AROUND.length) continue;
            Vec3 spot = who.position();
            if (round > 0) {
                Vec3 out = new Vec3(who.getX() - regent.getX(), 0.0, who.getZ() - regent.getZ());
                out = out.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, regent.yBodyRot) : out.normalize();
                spot = spot.add(out.yRot((float) Math.toRadians(AROUND[round - 1])).scale(SPREAD));
            }
            Vec3 mark = floor(level, spot);
            if (mark == null || !arena.within(mark, LEASH_MARGIN)) continue;
            Vec3 mouth = mouth(slot);
            jets.add(new Jet(slot, mark, flight(Math.hypot(mark.x - mouth.x, mark.z - mouth.z))));
        }
        return jets;
    }

    /** Ticks a jet flies, by how far it goes: a lob, never a line drive. */
    static int flight(double distance) {
        return Mth.clamp((int) Math.round(16 + distance * 0.6), 18, 30);
    }

    /** How far its arc climbs over the higher end, blocks. */
    private static double rise(double distance) {
        return Mth.clamp(3.0 + distance * 0.3, 4.0, 9.0);
    }

    /** Where the stack in run slot {@code slot} has its mouth on its firing frame, facing as the Regent does now. */
    Vec3 mouth(int slot) {
        double[] m = MOUTHS[slot];
        Vec3 local = new Vec3(m[0], m[1], -m[2]).scale(1.0 / 16.0);
        return regent.position().add(local.yRot(-regent.yBodyRot * Mth.DEG_TO_RAD));
    }

    /**
     * The jet in run slot {@code jet.slot()} leaves its stack's mouth, unless that stack was choked during the wind-up
     * or the Regent guttered: then nothing comes out (the clip's soot puff off a shut damper shows why).
     */
    private @Nullable FlueJetProjectile fire(ServerLevel level, Jet jet) {
        if (!regent.isAlive() || regent.stands() || !draws(RUN[jet.slot()])) return null;
        Vec3 mouth = mouth(jet.slot());
        double distance = Math.hypot(jet.mark().x - mouth.x, jet.mark().z - mouth.z);
        float damage = (float) regent.getAttributeValue(Attributes.ATTACK_DAMAGE) * DAMAGE;
        FlueJetProjectile shot = new FlueJetProjectile(level, regent, mouth, jet.mark(), jet.flight(), rise(distance), damage);
        level.addFreshEntity(shot);
        BossImpact.shake(level, mouth, 10.0, 0.08F, 4); // each stack's thump as it fires: the run rumbles
        return shot;
    }

    /**
     * The floor a body near {@code near} stands on: the nearest open block over something solid, within a couple of
     * blocks up or four down, at the top of what it stands on. Null over a drop or inside a wall.
     */
    private static @Nullable Vec3 floor(ServerLevel level, Vec3 near) {
        BlockPos at = BlockPos.containing(near.x, near.y + 0.5, near.z);
        for (int dy : new int[] {0, -1, 1, -2, 2, -3, -4}) {
            BlockPos p = at.offset(0, dy, 0);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
            BlockPos below = p.below();
            VoxelShape ground = level.getBlockState(below).getCollisionShape(level, below);
            if (ground.isEmpty()) continue;
            return new Vec3(near.x, below.getY() + ground.max(Direction.Axis.Y), near.z);
        }
        return null;
    }
}
