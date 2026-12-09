package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.client.BossFxClient;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationController;

/**
 * A boss clip's own effects: the particle and sound keyframes {@code tools/textures/anim_fx.py} bakes into its
 * animation file from {@code boss_drafts/<model>.effects.json}, played on each client as the clip reaches them, so the
 * maul throws embers as it rises and the stacks roar on the stoke wherever the choreography puts them. These are the
 * motion's effects; what a blow does where it lands stays with the server, which every player sees and hears whether
 * or not the boss is on their screen.
 */
public final class BossFx {
    private BossFx() {
    }

    /**
     * {@code controller}, playing its clips' effects keyframes. GeckoLib runs controllers only on the client, so the
     * handlers (and {@link BossFxClient}) are never reached on a server.
     */
    public static <T extends GeoAnimatable> AnimationController<T> on(AnimationController<T> controller) {
        controller.setParticleKeyframeHandler(event -> BossFxClient.particle(event));
        controller.setSoundKeyframeHandler(event -> BossFxClient.sound(event));
        return controller;
    }
}
