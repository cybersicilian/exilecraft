package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.RaisedAdds;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Command (docs/bosses/29-dread-queen.md § Phase 1, § Adds; #3113): two dread thralls climb from the floor at the walls,
 * cap six. They are Ice and Fire's thralls when that mod is loaded (zombies otherwise), behave as ordinary mobs, drop
 * nothing, and their blows on her count for nothing. Call the Banners (phase 2) asks for the nearest of them.
 */
final class DreadThralls {
    static final int CAP = 6, PER_COMMAND = 2;
    static final String TAG = "exile_frontier.queen_thrall";
    /** How far in from the leash's edge they climb out: at the walls. */
    static final double WALL_IN = 2.0;

    private final DreadQueenEntity queen;
    private final RaisedAdds adds;

    DreadThralls(DreadQueenEntity queen) {
        this.queen = queen;
        this.adds = new RaisedAdds(queen, TAG, CAP, DreadQueenEntity.PRESENT,
                () -> RaisedAdds.typeOr("iceandfire:dread_thrall", EntityType.ZOMBIE));
    }

    static boolean ours(net.minecraft.world.entity.Entity e) {
        return RaisedAdds.ours(e, TAG);
    }

    boolean can(ServerLevel level) {
        return adds.room(level) >= 1;
    }

    /** The command lands: two thralls at the walls, each on the side of a player (nearest walls first). */
    void command(ServerLevel level) {
        Vec3 c = queen.centre();
        List<Player> players = queen.players(DreadQueenEntity.PRESENT);
        double r = DreadQueenEntity.LEASH - WALL_IN;
        for (int i = 0; i < PER_COMMAND; i++) {
            double a;
            if (!players.isEmpty()) {
                Player p = players.get((i + queen.getRandom().nextInt(players.size())) % players.size());
                a = Math.atan2(p.getZ() - c.z, p.getX() - c.x) + (queen.getRandom().nextDouble() - 0.5) * 0.8;
            } else {
                a = queen.getRandom().nextDouble() * Math.PI * 2.0;
            }
            Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
            Mob thrall = adds.raise(level, at, 0);
            if (thrall == null) break;
            level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), at.x, at.y + 0.2, at.z, 16, 0.4, 0.2, 0.4, 0.03);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.5F, 0.6F);
        }
    }

    /** Call the Banners: the thrall nearest {@code to}, if any stands. */
    @org.jetbrains.annotations.Nullable Mob nearest(ServerLevel level, Vec3 to) {
        Mob best = null;
        double bestD = Double.MAX_VALUE;
        for (Mob m : adds.standing(level)) {
            double d = m.distanceToSqr(to);
            if (d < bestD) {
                bestD = d;
                best = m;
            }
        }
        return best;
    }

    void clear(ServerLevel level) {
        adds.clear(level);
    }
}
