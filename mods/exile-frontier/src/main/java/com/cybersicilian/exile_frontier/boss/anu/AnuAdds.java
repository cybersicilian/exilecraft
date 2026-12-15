package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.RaisedAdds;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Anu's adds (docs/bosses/27-anu.md § Attacks; #3099), each through {@link RaisedAdds}, so they drop nothing and their
 * blows on him count for nothing:
 * <ul>
 *   <li><b>Call the Embalmed</b> (phase 1 on): two embalmed piglins climb from the floor at the hall's edge, on the side
 *   of a player, cap four. Zombified piglins stand in until the embalmed model is made.</li>
 *   <li><b>Bone Revival</b> (phase 2 on): a fossil raised into a skeletal raptor for {@link #RAPTOR_LIFE} ticks that
 *   hunts the player furthest from the group, then crumbles; one at a time. A skeleton stands in until the raptor's
 *   model is made.</li>
 * </ul>
 * In the Weighing Hall the embalmed climb out at the foot of its walls ({@link AnuHall#wall}) and the raptor is
 * raised beside the rib pillar nearest its quarry ({@link AnuHall#pillarNear}).
 * Without a Weighing Hall (an egg, a call) "the walls" are {@link #WALL_R} from the hall's centre,
 * which is where he was called, and the raptor rises halfway to its quarry.
 */
final class AnuAdds {
    static final String EMBALMED = "exile_frontier.anu_embalmed", RAPTOR = "exile_frontier.anu_raptor";
    static final int EMBALMED_CAP = 4, PER_CALL = 2, RAPTOR_LIFE = 400;
    static final double WALL_R = 14.0;

    private final AnuEntity anu;
    private final RaisedAdds embalmed;
    private final RaisedAdds raptors;

    AnuAdds(AnuEntity anu) {
        this.anu = anu;
        this.embalmed = new RaisedAdds(anu, EMBALMED, EMBALMED_CAP, AnuEntity.PRESENT, () -> EntityType.ZOMBIFIED_PIGLIN);
        this.raptors = new RaisedAdds(anu, RAPTOR, 1, AnuEntity.PRESENT, () -> EntityType.SKELETON);
    }

    /** Whether {@code e} is one of his adds (its blows on him count for nothing). */
    static boolean ours(@Nullable Entity e) {
        return RaisedAdds.ours(e, EMBALMED) || RaisedAdds.ours(e, RAPTOR);
    }

    boolean canCall(ServerLevel level) {
        return embalmed.room(level) >= PER_CALL;
    }

    boolean canRevive(ServerLevel level) {
        return raptors.room(level) >= 1 && anu.players(AnuEntity.PRESENT).size() >= 1;
    }

    /** Call the Embalmed lands: two at the hall's edge, each on the side of a player. */
    void call(ServerLevel level) {
        Vec3 c = anu.hallCentre();
        List<Player> players = anu.players(AnuEntity.PRESENT);
        for (int i = 0; i < PER_CALL; i++) {
            double a = players.isEmpty() ? anu.getRandom().nextDouble() * Math.PI * 2.0 : side(c, players.get(
                    (i + anu.getRandom().nextInt(players.size())) % players.size()));
            Vec3 at = new Vec3(c.x + Math.cos(a) * WALL_R, c.y, c.z + Math.sin(a) * WALL_R);
            if (anu.hall() != null) at = anu.hall().wall(at);
            if (embalmed.raise(level, at, 0) == null) break;
            level.sendParticles(AnuRig.fx(AnuRig.P_ASH), at.x, at.y + 0.2, at.z, 16, 0.4, 0.2, 0.4, 0.03);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.5F, 0.5F);
        }
    }

    private double side(Vec3 c, Player p) {
        return Math.atan2(p.getZ() - c.z, p.getX() - c.x) + (anu.getRandom().nextDouble() - 0.5) * 0.8;
    }

    /** Bone Revival lands: the raptor rises from a rib pillar (or halfway to its quarry) and hunts the player furthest from the group. */
    void revive(ServerLevel level) {
        Player far = furthestFromGroup();
        if (far == null) return;
        Vec3 at = anu.hall() != null ? anu.hall().pillarNear(far.position()) : anu.position().add(far.position()).scale(0.5);
        Mob raptor = raptors.raise(level, at, 0);
        if (raptor == null) return;
        raptor.setTarget(far);
        level.sendParticles(AnuRig.fx(AnuRig.P_ASH), at.x, at.y + 0.5, at.z, 30, 0.5, 0.6, 0.5, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SKELETON_HORSE_AMBIENT, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    /** The player whose summed distance to the others is largest (alone: that one). */
    private @Nullable Player furthestFromGroup() {
        List<Player> players = anu.players(AnuEntity.PRESENT);
        Player best = null;
        double bestD = -1.0;
        for (Player p : players) {
            double d = 0.0;
            for (Player q : players) d += p.distanceTo(q);
            if (d > bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** Each tick: a raptor past its time crumbles. */
    void tick(ServerLevel level) {
        for (Mob raptor : raptors.standing(level)) {
            if (raptor.tickCount < RAPTOR_LIFE) continue;
            level.sendParticles(AnuRig.fx(AnuRig.P_ASH), raptor.getX(), raptor.getY() + 0.8, raptor.getZ(), 20, 0.4, 0.5, 0.4, 0.04);
            level.playSound(null, raptor.getX(), raptor.getY(), raptor.getZ(), SoundEvents.SKELETON_DEATH, SoundSource.HOSTILE, 1.5F, 0.6F);
            raptor.discard();
        }
    }

    void clear(ServerLevel level) {
        embalmed.clear(level);
        raptors.clear(level);
    }
}
