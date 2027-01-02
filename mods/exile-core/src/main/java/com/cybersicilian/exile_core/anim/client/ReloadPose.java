package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.ExileCore;
import com.nukateam.ntgl.client.util.handler.ClientReloadHandler;
import io.redspace.irons_artifice.item.GunItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Client-side reload playback. Keep timing on the player so camera changes never restart a clip. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class ReloadPose {
    private static final boolean NTGL = ModList.get().isLoaded("ntgl");
    private static final boolean IRONS = ModList.get().isLoaded("irons_artifice");

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        update(player, loading(player, InteractionHand.MAIN_HAND) ? InteractionHand.MAIN_HAND
                : loading(player, InteractionHand.OFF_HAND) ? InteractionHand.OFF_HAND : null);
    }

    private static boolean loading(AbstractClientPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) return false;
        if (IRONS && Irons.gun(stack)) return Irons.loading(stack);
        return NTGL && Ntgl.loading(player, hand);
    }

    // Keep optional mod classes out of the subscriber's signatures and class initialization.
    private static class Irons {
        static boolean gun(ItemStack stack) { return stack.getItem() instanceof GunItem; }
        static boolean loading(ItemStack stack) { return GunItem.isReloading(stack); }
    }

    private static class Ntgl {
        static boolean loading(AbstractClientPlayer player, InteractionHand hand) {
            return ClientReloadHandler.get().isReloading(player, hand);
        }
    }

    private record State(InteractionHand hand, Item gun, int start, boolean finishing) {}
    private static final Map<Entity, State> ACTIVE = new WeakHashMap<>();

    private ReloadPose() {}

    /** A null hand ends the reload. Only chamber if the same gun type is still in that hand. */
    private static void update(AbstractClientPlayer player, InteractionHand hand) {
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
