package com.cybersicilian.exile_core.technique.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.technique.TechniquePayload;
import com.cybersicilian.exile_core.technique.Techniques;
import dev.kosmx.playerAnim.api.IPlayable;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Plays techniques on the client: each priority a technique uses gets one playerAnimator {@link ModifierLayer} on the
 * player's animation stack (through {@link PlayerAnimationAccess}), made the first time it is needed.
 */
public final class TechniqueClient {
    /** Each player's technique layers by priority; weak, so a player entity that unloads takes its layers along. */
    private static final Map<AbstractClientPlayer, Map<Integer, ModifierLayer<IAnimation>>> LAYERS = new WeakHashMap<>();

    private TechniqueClient() {}

    public static void init() {
        Techniques.onPayload = TechniqueClient::handle;
    }

    private static void handle(TechniquePayload msg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity e = level.getEntity(msg.entityId());
        if (!(e instanceof AbstractClientPlayer player)) return;
        ModifierLayer<IAnimation> layer = layer(player, msg.priority());
        if (!msg.play()) {
            if (layer.getAnimation() != null) layer.replaceAnimationWithFade(fade(msg.fade()), null);
            return;
        }
        IPlayable playable = PlayerAnimationRegistry.getAnimation(msg.animation());
        if (playable == null) {
            ExileCore.LOGGER.warn("Technique animation {} is not loaded", msg.animation());
            return;
        }
        if (player == Minecraft.getInstance().player) com.cybersicilian.exile_core.anim.Moves.moment("combat/technique_windup");   // first person (#2885)
        while (layer.size() > 0) layer.removeModifier(0);
        if (msg.speed() != 1f) layer.addModifierLast(new SpeedModifier(msg.speed()));
        layer.replaceAnimationWithFade(fade(msg.fade()), playable.playAnimation());
    }

    private static AbstractFadeModifier fade(int ticks) {
        return AbstractFadeModifier.standardFadeIn(Math.max(1, ticks), Ease.INOUTSINE);
    }

    /** This player's layer at {@code priority}, added to their animation stack the first time. */
    private static ModifierLayer<IAnimation> layer(AbstractClientPlayer player, int priority) {
        return LAYERS.computeIfAbsent(player, p -> new HashMap<>()).computeIfAbsent(priority, pr -> {
            ModifierLayer<IAnimation> made = new ModifierLayer<>();
            PlayerAnimationAccess.getPlayerAnimLayer(player).addAnimLayer(pr, made);
            return made;
        });
    }
}
