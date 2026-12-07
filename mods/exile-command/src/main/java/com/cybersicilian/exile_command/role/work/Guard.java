package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.command.GuardPosts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.post.Defences;
import com.cybersicilian.exile_command.post.Posts;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Walks a beat, pausing at each end, and fights any hostile it sees within {@link #SIGHT} blocks. A guard never
 * shelters. Units without an attack only close in (an iron golem has its own). The town's alarm (#1922) sets the beat:
 * in peace home and the town's centre; under an alert the rally point and the centre; in battle it holds the muster
 * point (the bell that rang, else the rally point). A guard who sees an invader before the battle starts runs to the
 * nearest alarm bell and rings it. A guard the town put on a guard post (#1923, {@link Posts}) walks that post's beat
 * out and back instead, in peace and under an alert, and holds the post itself in battle; it fights what comes within
 * {@link GuardPosts#SIGHT} of the post and no further, and looks again every few seconds in case the post changed hands.
 */
public final class Guard extends Work {
    public static final double SIGHT = 16;
    private static final int PAUSE = 100, SWING = 20;
    /** A bell it can't reach in this many ticks is left: it fights instead. */
    private static final int RING_GIVE_UP = 400;

    /** How often a guard checks it still stands the post it walks (or has been given one). */
    private static final int POST_CHECK = 100;

    private final List<BlockPos> route = new ArrayList<>();
    @Nullable private GuardPosts.Post post;
    private int leg, pause, cooldown, running, checked;
    private Mob foe;
    private BlockPos bell;

    public Guard(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        route.clear();
        leg = 0;
        checked = 0;
        ServerLevel level = (ServerLevel) mob.level();
        post = Posts.postOf(level, mob).orElse(null);
        if (post != null) {
            beat(post);
            return true;
        }
        boolean commons = ModList.get().isLoaded("exile_commons");
        if (duty == Alarm.Duty.HOLD) {
            route.add(Alarms.muster(level, mob));
        } else {
            UUID town = Alarms.town(level, mob);
            Optional<BlockPos> rally = duty == Alarm.Duty.WATCH ? Alarms.rally(level, town) : Optional.empty();
            if (rally.isPresent()) route.add(rally.get());
            else if (commons) CommonsRoles.home(mob).ifPresent(route::add);
            if (commons) CommonsRoles.townCenter(level, mob.blockPosition()).ifPresent(route::add);
        }
        return !route.isEmpty() || foe().isPresent();
    }

    /** The post's walk, out along the beat and back, or the post alone in battle. */
    private void beat(GuardPosts.Post p) {
        List<GuardPosts.Spot> walk = duty == Alarm.Duty.HOLD ? List.of(p.at()) : p.walk();
        for (GuardPosts.Spot s : walk) route.add(Posts.pos(s));
        for (int i = walk.size() - 2; i > 0; i--) route.add(Posts.pos(walk.get(i)));
    }

    private Optional<Mob> foe() {
        return hostiles(mob, SIGHT).stream().filter(mob::hasLineOfSight).filter(this::inReach)
                .min(Comparator.comparingDouble(mob::distanceToSqr));
    }

    /** A posted guard fights only what comes near its post: it doesn't chase a foe off its stretch of wall. */
    private boolean inReach(Mob m) {
        if (post == null) return true;
        double r = GuardPosts.SIGHT + 4;
        return m.distanceToSqr(Vec3.atCenterOf(Posts.pos(post.at()))) <= r * r;
    }

    @Override
    public boolean tick() {
        if (cooldown > 0) cooldown--;
        if (++checked >= POST_CHECK && !samePost()) return find();
        if (foe == null || !foe.isAlive() || mob.distanceToSqr(foe) > SIGHT * SIGHT * 1.5 || !inReach(foe)) {
            foe = foe().orElse(null);
            if (foe != null) sighted(foe);
        }
        if (bell != null) {
            ringBell();
            return true;
        }
        if (foe != null) {
            fight();
            return true;
        }
        if (route.isEmpty()) return false;
        if (pause > 0) {
            pause--;
            return true;
        }
        if (walk(route.get(leg % route.size()), 2.0)) {
            leg++;
            pause = PAUSE;
        }
        return true;
    }

    /** Whether the town still has this guard on the post it walks (or still on none); resets the check's count. */
    private boolean samePost() {
        checked = 0;
        GuardPosts.Post now = Posts.postOf((ServerLevel) mob.level(), mob).orElse(null);
        return now == null ? post == null : post != null && now.equals(post);
    }

    /** An invader seen before the town is at battle: off to the nearest bell. */
    private void sighted(Mob seen) {
        if (bell != null || duty == Alarm.Duty.HOLD || !Defences.invader(seen)) return;
        bell = Alarms.nearestBell((ServerLevel) mob.level(), mob.blockPosition(), Alarms.BELL_REACH).orElse(null);
        running = 0;
    }

    private void ringBell() {
        if (walk(bell, 2.5)) {
            mob.swing(InteractionHand.MAIN_HAND);
            Alarms.ring((ServerLevel) mob.level(), bell);
            bell = null;
        } else if (++running > RING_GIVE_UP) {
            bell = null;
        }
    }

    private void fight() {
        mob.getLookControl().setLookAt(foe, 30F, 30F);
        double reach = mob.getBbWidth() * 2 + foe.getBbWidth();
        if (mob.distanceToSqr(foe) > reach * reach) {
            mob.getNavigation().moveTo(foe, 1.1);
        } else if (cooldown == 0 && mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(foe);
            cooldown = SWING;
        }
    }

    @Override
    public void stop() {
        super.stop();
        foe = null;
        bell = null;
    }

    @Override
    public Task task() {
        if (bell != null) return Task.RINGING;
        if (foe != null) return Task.FIGHTING;
        if (post != null) return Task.ON_POST;
        return duty == Alarm.Duty.HOLD ? Task.MUSTERING : Task.PATROLLING;
    }
}
