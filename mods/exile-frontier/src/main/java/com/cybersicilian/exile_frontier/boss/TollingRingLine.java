package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Bell Floor (docs/bosses/01-tolling-ring.md § Summon and arena, #2592): the Ring's anchor, where it was struck
 * down, and the <b>toll line</b> round it, a circle of radius {@link #FULL} drawn in blue-white sparks on the ground
 * every 1.5 blocks and drawn again every {@link #DRAW_EVERY} ticks. It grinds in to {@link #BREAKING} at the Breaking
 * and to {@link #LAST_HOUR} in the Last Hour, over {@link #CONTRACT_TICKS} each time. Anyone in the fight who is outside
 * the line when a toll or a Hush lands is caught by the <b>Peal</b> ({@link TollingRingNotes#strike}), airborne or
 * not, so nobody camps past it.
 *
 * <p>It is the Ring's leash as well: the Ring orbits the anchor ({@link #orbit}) inside the line and never crosses it,
 * and when nobody has been in the fight for {@link #REST_AFTER} ticks it goes home and rests, healing a hundredth of
 * its health a second up to the top of its phase.
 */
final class TollingRingLine {
    static final double FULL = 20.0;
    static final double BREAKING = 14.0;
    static final double LAST_HOUR = 10.0;
    static final int CONTRACT_TICKS = 60;
    /** In the fight: this far from the anchor across, and this far up or down. */
    static final double FIGHT_ACROSS = 32.0;
    static final double FIGHT_UP = 24.0;
    /** It orbits the anchor this far out and this high (the plan's leash). */
    static final double ORBIT = 6.0;
    static final double ORBIT_UP = 6.0;
    static final int REST_AFTER = 200;
    private static final int DRAW_EVERY = 10;
    private static final double SPACING = 1.5;

    private final TollingRingEntity ring;
    private @Nullable Vec3 anchor;
    private double from = FULL;
    private double to = FULL;
    /** Ticks into the current contraction, {@link #CONTRACT_TICKS} once it has settled. */
    private int contracting = CONTRACT_TICKS;
    private int empty;

    TollingRingLine(TollingRingEntity ring) {
        this.ring = ring;
    }

    /** The anchor: the ground under where it came down, set on its first tick (a fork's strike point, or an egg's). */
    Vec3 anchor() {
        if (anchor == null) {
            BlockPos ground = ring.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ring.blockPosition());
            anchor = Vec3.atBottomCenterOf(ground);
        }
        return anchor;
    }

    /** The line's radius now, easing in while it grinds. */
    double radius() {
        float t = Math.min(1.0F, contracting / (float) CONTRACT_TICKS);
        return Mth.lerp(t * t * (3.0F - 2.0F * t), from, to);
    }

    /** Grinds the line in to {@code radius} over {@link #CONTRACT_TICKS}, with a grinding chord. Never widens it. */
    void contract(ServerLevel level, double radius) {
        if (radius >= to) return;
        from = radius();
        to = radius;
        contracting = 0;
        Vec3 at = anchor();
        level.playSound(null, at.x, at.y, at.z, TollingRingNotes.sound("line_contract"), SoundSource.HOSTILE, 4.0F, 1.0F);
    }

    /** How far {@code p} is from the anchor, seen from above. */
    double across(Vec3 p) {
        Vec3 a = anchor();
        return Math.sqrt(Mth.square(p.x - a.x) + Mth.square(p.z - a.z));
    }

    /** Past the line: the Peal's. */
    boolean outside(Entity e) {
        return across(e.position()) > radius();
    }

    /** Everyone in the fight: the tolls reach them all, and the Peal those of them outside the line. */
    List<Player> fighters() {
        Vec3 a = anchor();
        AABB box = new AABB(a, a).inflate(FIGHT_ACROSS, FIGHT_UP, FIGHT_ACROSS);
        return ring.level().getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                && across(p.position()) <= FIGHT_ACROSS);
    }

    /** Where it hangs on its orbit at {@code angle}, {@code up} over the anchor: always inside the line. */
    Vec3 orbit(double angle, double radius, double up) {
        double r = Math.min(radius, Math.max(0.0, radius() - 2.0));
        return anchor().add(Math.cos(angle) * r, up, Math.sin(angle) * r);
    }

    /**
     * Server, every tick: the line eases and is drawn, and its rest is kept. Returns true while it rests (nobody in the
     * fight for {@link #REST_AFTER} ticks): then it has dropped its target and heals toward {@code top}, its phase's top
     * as a share of its health.
     */
    boolean tick(ServerLevel level, float top) {
        if (contracting < CONTRACT_TICKS) contracting++;
        if (ring.tickCount % DRAW_EVERY == 0) draw(level);
        empty = fighters().isEmpty() ? empty + 1 : 0;
        if (empty < REST_AFTER) return false;
        ring.setTarget(null);
        if (ring.tickCount % 20 == 0 && ring.getHealth() < ring.getMaxHealth() * top) {
            ring.heal(Math.min(ring.getMaxHealth() * 0.01F, ring.getMaxHealth() * top - ring.getHealth()));
        }
        return true;
    }

    /** The line in sparks on the ground, following the terrain; while it grinds in, the sparks are thrown inward. */
    private void draw(ServerLevel level) {
        Vec3 a = anchor();
        double r = radius();
        int points = Math.max(12, (int) Math.ceil(Mth.TWO_PI * r / SPACING));
        double inward = contracting < CONTRACT_TICKS ? 0.08 : 0.0;
        for (int i = 0; i < points; i++) {
            double angle = Mth.TWO_PI * i / points;
            double x = a.x + Math.cos(angle) * r;
            double z = a.z + Math.sin(angle) * r;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            if (Math.abs(y - a.y) > FIGHT_UP) continue; // a cliff edge past the fight: no line in the air
            level.sendParticles(TollingRingEntity.FX.get("line"), x, y + 0.1, z, 0,
                    -Math.cos(angle), 0.0, -Math.sin(angle), inward);
        }
    }

    void save(CompoundTag tag) {
        if (anchor == null) return;
        CompoundTag line = new CompoundTag();
        line.putDouble("X", anchor.x);
        line.putDouble("Y", anchor.y);
        line.putDouble("Z", anchor.z);
        line.putDouble("Radius", to);
        tag.put("TollLine", line);
    }

    void load(CompoundTag tag) {
        if (!tag.contains("TollLine")) return;
        CompoundTag line = tag.getCompound("TollLine");
        anchor = new Vec3(line.getDouble("X"), line.getDouble("Y"), line.getDouble("Z"));
        from = to = line.getDouble("Radius") > 0.0 ? line.getDouble("Radius") : FULL;
        contracting = CONTRACT_TICKS;
    }
}
