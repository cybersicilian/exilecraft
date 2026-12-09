package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * Its round at rest: with nobody to fight, it walks from post to post of its hall in turn (the Regent's flues), and at
 * each one stands {@code dwell} ticks and does its {@link Chore} there (stokes the flue, stirs the ladle). A boss that
 * rests is seen going about its life, and a player who comes in finds it at work, not standing in a T-pose by the door.
 * It leaves the navigation alone while the boss is already walking somewhere of its own (home on its leash).
 */
public final class Tend implements Passive {
    /** What it does at a post, once, as it arrives. */
    @FunctionalInterface
    public interface Chore {
        void at(FrontierBoss boss, ServerLevel level, BlockPos post);
    }

    private static final double NEAR = 3.0;
    private final Supplier<List<BlockPos>> posts;
    private final int dwell;
    private final double speed;
    private final Chore chore;
    private int next;
    private int waited;

    public Tend(Supplier<List<BlockPos>> posts, int dwell, double speed, Chore chore) {
        this.posts = posts;
        this.dwell = dwell;
        this.speed = speed;
        this.chore = chore;
    }

    @Override
    public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
        if (stance != Stance.REST) {
            waited = 0; // a fight broke the round off; it starts again from the post it was going to
            return;
        }
        List<BlockPos> all = posts.get();
        if (all.isEmpty()) return;
        BlockPos post = all.get(Math.floorMod(next, all.size()));
        if (boss.distanceToSqr(post.getX() + 0.5, boss.getY(), post.getZ() + 0.5) >= NEAR * NEAR) {
            waited = 0;
            // only when it walks nowhere else (its leash may be taking it home)
            if (boss.getNavigation().isDone() && !boss.getNavigation().moveTo(post.getX() + 0.5, post.getY(),
                    post.getZ() + 0.5, speed)) {
                next++; // no way there: the next post
            }
            return;
        }
        if (waited++ == 0) {
            boss.getNavigation().stop();
            boss.getLookControl().setLookAt(post.getX() + 0.5, post.getY() + 0.5, post.getZ() + 0.5);
            chore.at(boss, level, post);
        }
        if (waited >= dwell) {
            next++;
            waited = 0;
        }
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("Next", next);
    }

    @Override
    public void load(CompoundTag tag) {
        next = tag.getInt("Next");
    }
}
