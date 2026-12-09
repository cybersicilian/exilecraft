package com.cybersicilian.exile_frontier.boss.parts;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.Mob;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationDefinition;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationPlayer;

/**
 * Server: the loops a parted mob's hitboxes take under its moves, as its stance has it drawn ({@link BossParts#tick}):
 * the client's base, fall and legs controllers, played on the world clock or pinned to the fall's own.
 */
final class StancePose {
    private StancePose() {
    }

    /** Every clip a wounded body's stance can play on its hitboxes (Kneel, Gait). */
    private static final List<String> STANCE = List.of(Kneel.KNEEL, Kneel.DRAG,
            Kneel.ONE_KNEE + "left", Kneel.ONE_KNEE + "right", Kneel.HOBBLE + "left", Kneel.HOBBLE + "right",
            Kneel.BRACE + "left", Kneel.BRACE + "right", Kneel.CRUTCH + "left", Kneel.CRUTCH + "right",
            Gait.PRONE, Gait.CRAWL, Gait.DOWNED, Gait.LIE, Gait.TRAIL);
    private static final List<String> FALLING = List.of(Gait.TOPPLE, Gait.PUSH_UP);

    /**
     * The loops under its moves, as its stance has them drawn (the client's base, fall and legs controllers): standing,
     * its walk or idle; on a knee, its legs' kneel or hobble and its arms' brace or crutch; fallen, the topple, lying
     * downed and the push up, each pinned to the tick of the fall it is drawn at, then propped or crawling, its legs out
     * behind. The server adds clips where a client stacks them, so a loop that poses the arms gives way to a move
     * (scaled off while one plays) rather than adding to it.
     */
    static void pose(BossParts parts, Mob boss, AnimationPlayer player, CutBlend cuts, boolean walking) {
        Parted parted = boss instanceof Parted p ? p : null;
        Gait gait = parted == null ? null : parted.gait();
        Limbs.Stance stance = parted == null ? Limbs.Stance.STAND : parted.limbs().stance(parts);
        boolean moving = gait != null ? gait.moving() : walking;
        Set<String> on = new HashSet<>();
        String falling = null;
        float t = 0;
        boolean upright = stance == Limbs.Stance.STAND;
        if (stance == Limbs.Stance.KNEEL && parted != null) {
            String legs = Kneel.legs(parted, moving), arms = Kneel.arms(parted, moving);
            if (legs != null) on.add(legs);
            if (arms != null) on.add(arms);
            upright = arms == null; // on both knees: its arms keep the idle and walk
        } else if (stance == Limbs.Stance.PRONE && gait != null) {
            t = gait.sinceFell(0.0F);
            on.add(moving ? Gait.TRAIL : Gait.LIE);
            if (boss.isDeadOrDying() || t >= Fall.TOPPLE && t < Fall.RISE) on.add(Gait.DOWNED);
            else if (t < Fall.TOPPLE) falling = Gait.TOPPLE;
            else if (t < Fall.RISEN) {
                falling = Gait.PUSH_UP;
                t -= Fall.RISE;
            } else on.add(moving ? Gait.CRAWL : Gait.PRONE);
        }
        loop(boss, player, "walk", walking && upright);
        loop(boss, player, "idle", !walking && upright);
        for (String clip : STANCE) loop(boss, player, clip, on.contains(clip));
        for (String clip : FALLING) pin(player, clip, clip.equals(falling) ? t : -1);
        boolean move = cuts.playing(player);
        for (String clip : on) {
            if (!clip.equals(Gait.LIE) && !clip.equals(Gait.TRAIL) && !clip.startsWith(Kneel.ONE_KNEE)
                    && !clip.startsWith(Kneel.HOBBLE) && player.isPlaying(clip)) {
                player.setScale(clip, move ? 0.0F : 1.0F); // arms: a move's pose, not the loop's added to it
            }
        }
    }

    /** Plays a one-shot clip held at {@code tick} (its place in the fall), or stops it ({@code tick} below 0). */
    private static void pin(AnimationPlayer player, String clip, float tick) {
        if (player.getAnimation(clip) == null) return;
        if (tick < 0) {
            player.stopAnimation(clip);
            return;
        }
        if (!player.isPlaying(clip)) player.playAnimation(clip, 0.0F, true);
        player.setAnimationTick(clip, tick);
    }

    /**
     * Plays or stops a looping clip, held to the world clock (game time, modulo its length), the same point
     * {@link WorldClockController} draws it at on every client, so a spinning ring's hitboxes stand where it is drawn.
     */
    private static void loop(Mob boss, AnimationPlayer player, String clip, boolean on) {
        AnimationDefinition def = player.getAnimation(clip);
        if (def == null) return;
        if (!on) {
            player.stopAnimation(clip);
            return;
        }
        player.playAnimation(clip); // a no-op while it plays
        double length = Math.max(1.0, def.lengthInSeconds() * 20.0);
        player.setAnimationTick(clip, (float) (boss.level().getGameTime() % length));
    }

}
