package com.cybersicilian.exile_core.forms.client;

import com.cybersicilian.exile_core.forms.BeastSync;
import com.cybersicilian.exile_core.remodel.Remodel;
import com.cybersicilian.exile_core.remodel.client.RemodelAnimatable;
import com.cybersicilian.exile_core.remodel.client.RemodelRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;

/**
 * The werewolf's beast shape as others see it (#1110, #2837): while a player is heard to be in beast shape
 * ({@link BeastSync}), the player model is replaced by our drawn GeckoLib werewolf ({@code remodel/werewolf}, written by
 * tools/textures/werewolf_build.py), played through the remodel pipeline: {@code walk} and {@code run} by the player's
 * speed, {@code howl} while crouched and still, {@code idle} otherwise. The renderer draws the player entity itself, so
 * its body and head yaw, head pitch and gait follow the player's with no stand-in. First-person hands are untouched
 * (the event only draws bodies).
 */
public final class BeastLook {
    /** The beast's row: not in {@link Remodel#ALL}, which would reskin every player. */
    private static final Remodel BEAST = Remodel.of("minecraft:player", 0.9F, "grey", "howl", "run", "walk", "idle");
    private static RemodelRenderer<Player> renderer;

    private BeastLook() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers e) ->
                renderer = new RemodelRenderer<>(e.getContext(), new RemodelAnimatable(EntityType.PLAYER, BEAST)));
        NeoForge.EVENT_BUS.addListener(BeastLook::onRender);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> BeastSync.forget());
    }

    private static void onRender(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        if (renderer == null || !BeastSync.heard(p.getId())) return;
        e.setCanceled(true);
        if (p.isInvisible()) return;
        renderer.render(p, p.getYRot(), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
    }
}
