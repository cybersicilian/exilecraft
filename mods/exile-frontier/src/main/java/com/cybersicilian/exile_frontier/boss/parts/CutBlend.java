package com.cybersicilian.exile_frontier.boss.parts;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Smooth cuts (Ian, 2026-12-03: "When animation cancelling for bosses, I'd like it to be smooth"). A boss's moves play
 * one at a time with no blend in front of them, so each starts on the server's tick (docs/bosses/README.md § Building
 * a boss's look, step 6). A move cut short, by another move, a stagger, a finisher or death, or a move ending onto
 * the idle, would then jump to the next pose. Instead the next clip plays at once and on time, and the jump is eased
 * off over {@link #TICKS}: on every client the bones either clip moves carry the difference and let it go
 * ({@code client/CutBlendClient}), and on the server the cut move holds where it was cut and fades off the hitboxes
 * as the new one plays (this class), so a hitbox stays on its bone as drawn.
 */
public final class CutBlend {
    /**
     * How long a cut takes to settle: a quarter second, shorter than any move's wind-up, so a blow still lands on its
     * clip's own pose ({@link BossParts#boneAt}).
     */
    public static final int TICKS = 5;

    /** How far a cut {@code ticks} old has settled, 0 (just cut) to 1 (done), easing in and out. */
    public static float settled(double ticks) {
        float t = (float) Mth.clamp(ticks / TICKS, 0.0, 1.0);
        return t * t * (3.0F - 2.0F * t);
    }

    /** The move playing on the hitboxes (the last clip {@link #start}ed as one), or null. */
    private @Nullable String move;
    /** Clips cut short, held where they were cut, by ticks since the cut. */
    private final Map<String, Integer> fading = new HashMap<>();

    /**
     * Server: {@code clip} plays from its start. A move (the clients' "action" controller) cuts the move before it; a
     * clip on a track of its {@code own} (a pose held under the moves, the Matriarch's hang) cuts nothing. A move
     * started again while it plays starts over at once: one clip can't fade out of itself.
     */
    void start(AnimationPlayer player, String clip, boolean own) {
        if (player.getAnimation(clip) == null) return;
        fading.remove(clip);
        player.stopAnimation(clip);
        if (!own) {
            if (move != null && !move.equals(clip)) cut(player, move);
            move = clip;
        }
        player.playAnimation(clip);
    }

    /** Server: {@code clip} stops early. It holds where it is and fades off the hitboxes over {@link #TICKS}. */
    void cut(AnimationPlayer player, String clip) {
        if (clip.equals(move)) move = null;
        if (!player.isPlaying(clip) || fading.containsKey(clip)) return;
        player.setSpeed(clip, 0.0F);
        fading.put(clip, 0);
    }

    /** Server: whether a move plays on the hitboxes now (one started and not yet over or cut). */
    boolean playing(AnimationPlayer player) {
        return move != null && player.isPlaying(move);
    }

    /** Server, every tick after the player's own: each cut clip fades on, and goes once it has settled. */
    void tick(AnimationPlayer player) {
        for (Iterator<Map.Entry<String, Integer>> it = fading.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Integer> e = it.next();
            int age = e.getValue() + 1;
            if (age >= TICKS || !player.isPlaying(e.getKey())) {
                player.stopAnimation(e.getKey());
                it.remove();
            } else {
                e.setValue(age);
                player.setScale(e.getKey(), 1.0F - settled(age));
            }
        }
    }
}
