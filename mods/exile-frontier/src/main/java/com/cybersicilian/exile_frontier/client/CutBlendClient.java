package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.parts.CutBlend;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationProcessor.QueuedAnimation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.model.GeoModel;

/**
 * The drawn half of {@link CutBlend}. A boss's "action" controller plays its moves with no GeckoLib transition (one
 * starts the clip late, behind the server), so a move cut by another, or ending onto the idle, would jump. Each frame
 * this watches the controller's clip. On a cut, every bone either clip moves keeps the difference between where it was
 * last drawn and where the new pose puts it, and lets it go over {@link CutBlend#TICKS} while the new clip plays on
 * underneath, on time: the new move shows at once, its motion with it, and the jump eases away. A second cut while one
 * settles starts from the pose as drawn, so nothing ever jumps. A cut nobody saw (the boss off screen) just shows.
 * Kept per entity on its GeckoLib manager; {@link BossGeoRenderer} calls it between posing the model and drawing it.
 */
final class CutBlendClient {
    private static final DataTicket<CutBlendClient> TICKET = new DataTicket<>("exile_frontier:cut_blend", CutBlendClient.class);
    /** The controller whose clips cut one another (docs/bosses/README.md § Building a boss's look, step 6). */
    private static final String ACTION = "action";
    /** Last drawn longer ago than this (ticks), nobody saw the old pose: a cut simply shows. */
    private static final double SEEN = 3.0;
    /** Each bone's rotation, position and scale, three axes each; rotations first. */
    private static final int CHANNELS = 9;
    private static final float TURN = (float) (Math.PI * 2.0);

    private GeoBone[] bones = new GeoBone[0];
    /** Each bone's pose as last drawn. */
    private float[] drawn = new float[0];
    /** What each easing bone still carries at the cut: drawn less posed. */
    private float[] offset = new float[0];
    private boolean[] easing = new boolean[0];
    private final float[] posed = new float[CHANNELS];
    private double drawnAt = Double.NEGATIVE_INFINITY;
    private double cutAt = Double.NEGATIVE_INFINITY;
    /** The action clip last drawn, null while the controller is stopped. */
    private @Nullable QueuedAnimation playing;

    private CutBlendClient() {
    }

    /** After GeckoLib has posed {@code animatable}'s model and before it is drawn: eases a cut on its action controller. */
    static <T extends GeoAnimatable> void ease(GeoModel<T> model, T animatable, long instanceId) {
        AnimatableManager<T> manager = animatable.getAnimatableInstanceCache().getManagerForId(instanceId);
        AnimationController<T> action = manager.getAnimationControllers().get(ACTION);
        if (action == null) return;
        CutBlendClient blend = manager.getData(TICKET);
        if (blend == null) manager.setData(TICKET, blend = new CutBlendClient());
        blend.ease(model.getAnimationProcessor().getRegisteredBones(), action, manager.getLastUpdateTime());
    }

    private void ease(Collection<GeoBone> live, AnimationController<?> action, double now) {
        if (live.size() != bones.length || bones.length > 0 && live.iterator().next() != bones[0]) remember(live);
        QueuedAnimation clip = action.getAnimationState() == AnimationController.State.STOPPED ? null : action.getCurrentAnimation();
        if (clip != playing) {
            if (now - drawnAt <= SEEN) cut(playing, clip, now);
            playing = clip;
        }
        float left = 1.0F - CutBlend.settled(now - cutAt);
        for (int i = 0; i < bones.length; i++) {
            if (easing[i]) {
                if (left <= 0.0F) easing[i] = false;
                else shift(bones[i], offset, i * CHANNELS, left);
            }
            read(bones[i], drawn, i * CHANNELS);
        }
        drawnAt = now;
    }

    /** The model's bones (first seen, or reloaded): nothing drawn yet, nothing easing. */
    private void remember(Collection<GeoBone> live) {
        bones = live.toArray(GeoBone[]::new);
        drawn = new float[bones.length * CHANNELS];
        offset = new float[bones.length * CHANNELS];
        easing = new boolean[bones.length];
        drawnAt = Double.NEGATIVE_INFINITY;
    }

    /** {@code from} gave way to {@code to} (either null for the controller stopped): the bones either moves take the jump. */
    private void cut(@Nullable QueuedAnimation from, @Nullable QueuedAnimation to, double now) {
        Set<String> moved = new HashSet<>();
        keyed(from, moved);
        keyed(to, moved);
        for (int i = 0; i < bones.length; i++) {
            if (!easing[i] && !moved.contains(bones[i].getName())) continue;
            read(bones[i], posed, 0);
            int at = i * CHANNELS;
            boolean any = false;
            for (int c = 0; c < CHANNELS; c++) {
                float d = drawn[at + c] - posed[c];
                if (c < 3) d -= TURN * Math.round(d / TURN); // a rotation goes the short way round
                offset[at + c] = d;
                any |= Math.abs(d) > 1.0E-4F;
            }
            easing[i] = any;
        }
        cutAt = now;
    }

    private static void keyed(@Nullable QueuedAnimation clip, Set<String> into) {
        if (clip == null) return;
        for (BoneAnimation bone : clip.animation().boneAnimations()) into.add(bone.boneName());
    }

    private static void read(GeoBone b, float[] into, int at) {
        into[at] = b.getRotX();
        into[at + 1] = b.getRotY();
        into[at + 2] = b.getRotZ();
        into[at + 3] = b.getPosX();
        into[at + 4] = b.getPosY();
        into[at + 5] = b.getPosZ();
        into[at + 6] = b.getScaleX();
        into[at + 7] = b.getScaleY();
        into[at + 8] = b.getScaleZ();
    }

    private static void shift(GeoBone b, float[] by, int at, float k) {
        b.setRotX(b.getRotX() + by[at] * k);
        b.setRotY(b.getRotY() + by[at + 1] * k);
        b.setRotZ(b.getRotZ() + by[at + 2] * k);
        b.setPosX(b.getPosX() + by[at + 3] * k);
        b.setPosY(b.getPosY() + by[at + 4] * k);
        b.setPosZ(b.getPosZ() + by[at + 5] * k);
        b.setScaleX(b.getScaleX() + by[at + 6] * k);
        b.setScaleY(b.getScaleY() + by[at + 7] * k);
        b.setScaleZ(b.getScaleZ() + by[at + 8] * k);
    }
}
