package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Hollow's arena seal (#183), the seal BossArena will carry (#560): a Resonance wall, a vertical cylinder around
 * where the fight began, that nobody inside can leave until the fight ends. It forms when the boss first takes a
 * player as its target, and every player inside it is sealed in, including anyone who walks in later. Fair from
 * the player's side: the wall shows as a ring of motes on the stretch near each sealed player, so nobody meets it
 * unseen (Hollow's own {@code wall} particle, the same in every boss's arena and seen at any particle setting);
 * walking into it pushes you back in with a chime; leaving by pearl or Recall puts you back on its inside
 * edge. Death lets you go (you wake in your pod and may walk back in). When no sealed player is left inside, the
 * wall drops. The seal keeps no save data: after a reload it forms again on the boss's next target.
 */
public final class ArenaSeal {
    /** How often players are checked and the wall is drawn. */
    private static final int CHECK_EVERY = 5;
    /** Past this far outside the wall a sealed player was moved (pearl, Recall), not walked, and is put back. */
    private static final double PULL_BEYOND = 4.0;
    /** The wall is drawn this far along its edge either side of each sealed player. */
    private static final double DRAW_REACH = 10.0;

    private double radius;
    private Vec3 centre;
    /** Where the wall will stand when it seals, if the boss has an arena of its own (#2655); else where the boss is. */
    private @Nullable Vec3 anchor;
    private final Set<UUID> sealedIn = new HashSet<>();

    public ArenaSeal(double radius) {
        this.radius = radius;
    }

    /**
     * Sets the wall's radius for a boss whose ground is sized when it rises (the Ooze Regent's curtain stands at its
     * rim + 1, #2650). The constructor's figure holds until then.
     */
    public void setRadius(double radius) {
        this.radius = radius;
    }

    public double radius() {
        return radius;
    }

    /**
     * Stands the wall round {@code at} when it seals, not round where the boss happens to be when it first takes a
     * target (the Ooze Regent's curtain rings its pool, #2655). Null goes back to the boss's position.
     */
    public void anchorAt(@Nullable Vec3 at) {
        this.anchor = at;
    }

    /** Where the wall stands (its centre), or null while it is open. */
    public @Nullable Vec3 centre() {
        return centre;
    }

    public boolean sealed() {
        return centre != null;
    }

    public boolean holds(Player player) {
        return sealedIn.contains(player.getUUID());
    }

    /** Ends the seal (the boss fell, left, or the mode is not Hollow). */
    public void open() {
        centre = null;
        sealedIn.clear();
    }

    /** Called every server tick by the boss; {@code hollow} is whether the world is in Hollow. */
    public void tick(Mob boss, boolean hollow) {
        if (!hollow || !boss.isAlive()) {
            open();
            return;
        }
        if (centre == null) {
            if (!(boss.getTarget() instanceof Player)) {
                return;
            }
            centre = anchor != null ? anchor : boss.position();
        }
        if (boss.tickCount % CHECK_EVERY != 0 || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        boolean anyInside = false;
        for (ServerPlayer p : level.players()) {
            double d = flat(p.position());
            if (!p.isAlive() || p.isSpectator()) {
                sealedIn.remove(p.getUUID());
                continue;
            }
            if (d < radius) {
                sealedIn.add(p.getUUID());
            }
            if (!sealedIn.contains(p.getUUID())) {
                continue;
            }
            if (d > radius + PULL_BEYOND * 8) {
                sealedIn.remove(p.getUUID());   // carried far off by something we don't know; let them go
                continue;
            }
            anyInside = true;
            if (d > radius + PULL_BEYOND) {
                Vec3 back = edge(p.position(), radius - 2.0);
                p.teleportTo(level, back.x, p.getY(), back.z, p.getYRot(), p.getXRot());
                chime(level, back);
            } else if (d > radius - 0.75) {
                Vec3 in = centre.subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.7);
                p.setDeltaMovement(in.x, 0.25, in.z);
                p.hurtMarked = true;
                chime(level, edge(p.position(), radius));
            }
            draw(level, p);
        }
        if (!anyInside) {
            open();
        }
    }

    /** Horizontal distance from the centre. */
    private double flat(Vec3 at) {
        double dx = at.x - centre.x;
        double dz = at.z - centre.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The point at distance {@code r} from the centre in the direction of {@code at}. */
    private Vec3 edge(Vec3 at, double r) {
        Vec3 out = at.subtract(centre).multiply(1, 0, 1);
        out = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : out.normalize();
        return new Vec3(centre.x + out.x * r, at.y, centre.z + out.z * r);
    }

    /** The stretch of wall nearest a player: motes every block and a half along it, three high. */
    private void draw(ServerLevel level, ServerPlayer p) {
        double toward = Math.atan2(p.getZ() - centre.z, p.getX() - centre.x);
        double span = DRAW_REACH / radius;
        var wall = BossParticles.of("hollow").get("wall");
        for (double a = toward - span; a <= toward + span; a += 1.5 / radius) {
            double x = centre.x + Math.cos(a) * radius;
            double z = centre.z + Math.sin(a) * radius;
            for (int h = 0; h < 3; h++) {
                level.sendParticles(wall, x, p.getY() + h * 1.2, z, 1, 0, 0.2, 0, 0);
            }
        }
    }

    private static void chime(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.0F, 0.6F);
    }
}
