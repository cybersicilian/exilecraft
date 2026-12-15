package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowForces.Cast;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The scheduler of phases 1 and 2 (docs/bosses/20-hollow-star.md, #3102). Phase 1: the awake face casts its force every
 * {@link #CAST_P1} ticks and the Lance fires at the farthest player every {@link #LANCE_P1}, offset by half. Phase 2:
 * the awake face alternates its two casts every {@link #CAST_P2} (a dark emblem's face casts nothing), the face that
 * just turned away keeps casting its phase 1 cast every {@link #AWAY_P2} until the next turn, and the Lance fires at
 * the two farthest every {@link #LANCE_P2}. No tell starts while it turns or in the 60 ticks after a Glare. It also
 * keeps what phase 2's casts leave: the Slag Reefs and the spires, which go at each turn.
 */
final class HollowCasts {
    static final int CAST_P1 = 220, LANCE_P1 = 220, CAST_P2 = 180, AWAY_P2 = 320, LANCE_P2 = 200;
    static final int SPIRE_EVERY = 40, SPIRE_CRACKLE = 10, REEF_BURN = 20;

    private final HollowStarEntity star;
    private final List<Cast> running = new ArrayList<>();
    private final List<Vec3> spires = new ArrayList<>();
    private final FightBlocks.Laid reefs = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(Blocks.ORANGE_STAINED_GLASS)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    });
    private int castIn = CAST_P1, lanceIn = LANCE_P1 / 2, awayIn = AWAY_P2, quiet;
    private boolean second;
    private Force away;

    HollowCasts(HollowStarEntity star) {
        this.star = star;
    }

    List<Vec3> spires() {
        return spires;
    }

    void spire(Vec3 at) {
        spires.add(at);
    }

    FightBlocks.Laid reefs() {
        return reefs;
    }

    void quiet(int ticks) {
        quiet = Math.max(quiet, ticks);
    }

    boolean busy() {
        return !running.isEmpty();
    }

    void start(Cast cast) {
        running.add(cast);
    }

    /** Runs every cast in flight; then, in phases 1 and 2, starts what is due. */
    void tick(ServerLevel level, List<Player> players) {
        running.removeIf(c -> c.tick(level, players));
        reefs.tick(level);
        if (quiet > 0) quiet--;
        tickSpires(level, players);
        if (star.tickCount % REEF_BURN == 0) burnOnReefs(level, players);
        if (star.phase() >= 3 || players.isEmpty() || star.windingUp() || quiet > 0) return;
        if (star.phase() == 1) {
            if (--castIn <= 0) {
                castIn = CAST_P1;
                start(first(star.awake(), star.awakeFace()));
            }
            if (--lanceIn <= 0) {
                lanceIn = LANCE_P1;
                for (Player p : star.hoard().hunted(level, players, star.centre(), 1)) start(new HollowForces.Lance(star, star.slit(), p));
            }
            return;
        }
        if (--castIn <= 0) {
            castIn = CAST_P2;
            Force f = star.awake();
            if (!star.dark(f)) {
                start(second ? HollowCasts.this.second(level, f, star.awakeFace(), players) : first(f, star.awakeFace()));
                second = !second;
            }
        }
        if (away != null && !star.dark(away) && --awayIn <= 0) {
            awayIn = AWAY_P2;
            start(first(away, star.faceOf(away)));
        }
        if (--lanceIn <= 0) {
            lanceIn = LANCE_P2;
            for (Player p : star.hoard().hunted(level, players, star.centre(), 2)) start(new HollowForces.Lance(star, star.slit(), p));
        }
    }

    /** A force's phase 1 cast, from {@code origin}. */
    Cast first(Force f, Vec3 origin) {
        star.act(HollowStarRig.Act.cast(f));
        return switch (f) {
            case MOTION -> new HollowForces.Inhale(star, origin);
            case HEAT -> new HollowForces.Glassfall(star, origin);
            case CURRENT -> new HollowForces.ArcChain(star, origin);
            case LIGHT -> new HollowForces.Glare(star, origin);
        };
    }

    /** A force's phase 2 cast, from {@code origin}, aimed at {@code players}. */
    Cast second(ServerLevel level, Force f, Vec3 origin, List<Player> players) {
        star.act(HollowStarRig.Act.cast(f));
        Player target = players.get(star.getRandom().nextInt(players.size()));
        return switch (f) {
            case MOTION -> new HollowForces.Flywheel(star, origin, new Vec3(target.getX(), star.floorY(), target.getZ())
                    .add(star.toLanding().scale(12.0)));
            case HEAT -> new HollowForces.SlagReef(star, origin, spots(players, Math.max(1, Math.min(5, players.size() - 1))));
            case CURRENT -> new HollowForces.SpireFall(star, origin, spots(players, Math.max(1, players.size() / 2)));
            case LIGHT -> new HollowForces.LensBurn(star, origin, target);
        };
    }

    /** {@code n} marks on the floor under players, chosen at random. */
    private List<Vec3> spots(List<Player> players, int n) {
        List<Player> pick = new ArrayList<>(players);
        java.util.Collections.shuffle(pick, new java.util.Random(star.getRandom().nextLong()));
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < Math.min(n, pick.size()); i++) {
            out.add(new Vec3(pick.get(i).getX(), star.floorY(), pick.get(i).getZ()));
        }
        return out;
    }

    /** A spire arcs to anyone within 3 every 40 ticks, after a 10-tick crackle ring. */
    private void tickSpires(ServerLevel level, List<Player> players) {
        if (spires.isEmpty()) return;
        int t = star.tickCount % SPIRE_EVERY;
        for (Vec3 s : spires) {
            if (t % 5 == 0) level.sendParticles(HollowStarRig.fx(HollowStarRig.P_ARC), s.x, s.y, s.z, 2, 0.2, 2.0, 0.2, 0);
            if (t >= SPIRE_EVERY - SPIRE_CRACKLE && t % 2 == 0) {
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    level.sendParticles(HollowStarRig.fx(HollowStarRig.P_ARC), s.x + Math.cos(a) * 3, star.floorY() + 0.2,
                            s.z + Math.sin(a) * 3, 1, 0, 0, 0, 0);
                }
            }
            if (t != 0) continue;
            for (Player p : players) {
                if (p.position().distanceTo(new Vec3(s.x, p.getY(), s.z)) <= 3.0) star.strikes().hit(level, p, 0.10F, "spire");
            }
        }
    }

    /** Touching a reef burns 5% every 20 ticks. */
    private void burnOnReefs(ServerLevel level, List<Player> players) {
        if (reefs.isEmpty()) return;
        for (Player p : players) {
            for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(p.getBoundingBox().inflate(0.2).getMinPosition()),
                    BlockPos.containing(p.getBoundingBox().inflate(0.2).getMaxPosition()))) {
                if (reefs.has(q)) {
                    star.strikes().hit(level, p, 0.05F, "reef");
                    p.igniteForSeconds(1.0F);
                    break;
                }
            }
        }
    }

    /** The Star turned: the face that went away keeps casting; reefs and spires go. */
    void turned(ServerLevel level, Force wasAwake) {
        away = star.phase() >= 2 ? wasAwake : null;
        awayIn = AWAY_P2;
        reefs.undoAll(level);
        spires.clear();
    }

    /** The fight ends or reseals: everything stops and every reef goes. */
    void clear(ServerLevel level) {
        running.clear();
        spires.clear();
        reefs.undoAll(level);
    }
}
