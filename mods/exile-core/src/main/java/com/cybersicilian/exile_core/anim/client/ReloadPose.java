package com.cybersicilian.exile_core.anim.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/** Client-side reload playback. Keep timing on the player so camera changes never restart a clip. */
public final class ReloadPose {
    private record State(InteractionHand hand, Item gun, int start, boolean finishing) {}
    private static final Map<Entity, State> ACTIVE = new WeakHashMap<>();

    private ReloadPose() {}

    /** A null hand ends the reload. Only chamber if the same gun type is still in that hand. */
    public static void update(AbstractClientPlayer player, InteractionHand hand) {
        State state = ACTIVE.get(player);
        if (!player.isAlive() || player.isSpectator()) {
            ACTIVE.remove(player);
        } else if (hand != null) {
            Item gun = player.getItemInHand(hand).getItem();
            if (state == null || state.finishing || state.hand != hand || state.gun != gun)
                ACTIVE.put(player, new State(hand, gun, player.tickCount, false));
        } else if (state != null) {
            if (!player.getItemInHand(state.hand).is(state.gun)) ACTIVE.remove(player);
            else if (!state.finishing) ACTIVE.put(player, new State(state.hand, state.gun, player.tickCount, true));
            else if (!playing(player)) ACTIVE.remove(player);
        }
    }

    public static boolean playing(Entity entity) {
        return sample(entity, entity.tickCount, null);
    }

    public static boolean apply(PlayerModel<?> model, LivingEntity entity, float age) {
        return age > 0 && sample(entity, age, model);
    }

    // The Moves yield check and the model pass must agree even when a resource pack omits a clip.
    private static boolean sample(Entity entity, float age, PlayerModel<?> model) {
        if (!(entity instanceof AbstractClientPlayer player)) return false;
        State state = ACTIVE.get(player);
        if (state == null || !player.getItemInHand(state.hand).is(state.gun)) return false;
        float seconds = (age - state.start) / 20f;
        if (seconds < 0) return false;
        Clips.Clip clip = Clips.get(state.finishing ? "exile.combat.gun_chamber" : "exile.combat.gun_reload");
        if (clip == null) return false;
        if (seconds >= clip.length()) {
            if (state.finishing) return false;
            seconds -= clip.length();
            clip = Clips.get("exile.combat.gun_reloading");
            if (clip == null || clip.length() <= 0) return false;
            seconds %= clip.length();
        }
        if (model != null) {
            boolean left = player.getMainArm() == HumanoidArm.LEFT;
            WorkPose.applyClip(model, clip, seconds, state.hand == InteractionHand.MAIN_HAND ? left : !left);
        }
        return true;
    }
}
