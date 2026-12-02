package com.cybersicilian.exile_legends.talk;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Sneak and use with an empty hand on a townsperson to talk (#674); a plain use stays a gift or their talk box. */
public final class TalkInit {
    private TalkInit() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(TalkNet.Open.TYPE, TalkNet.Open.CODEC, (msg, ctx) -> ctx.enqueueWork(
                        () -> com.cybersicilian.exile_legends.talk.client.TalkScreen.open(msg)))
                .playToServer(TalkNet.Choose.TYPE, TalkNet.Choose.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) TalkActions.choose(p, msg);
                })));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(TalkBook.INSTANCE));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, TalkInit::onInteract);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(e.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return;
        if (TalkActions.open(player, e.getTarget())) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
    }
}
