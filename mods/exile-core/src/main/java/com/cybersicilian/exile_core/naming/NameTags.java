package com.cybersicilian.exile_core.naming;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Naming a name tag from the hand (port of Convenient Name Tags' idea, #897): using a name tag in the air opens a small
 * text screen (client, {@code naming/client/NameTagScreen}) and its {@link Rename} sets the tag's name on the server,
 * with no anvil and no XP. Sneak-use clears the name. Other items still go to the anvil.
 */
public final class NameTags {
    private NameTags() {}

    /** Client to server: name (or, blank, clear) the name tag in this hand. */
    public record Rename(boolean offhand, String name) implements CustomPacketPayload {
        public static final Type<Rename> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rename_tag"));
        public static final StreamCodec<FriendlyByteBuf, Rename> CODEC = StreamCodec.of(
                (buf, r) -> { buf.writeBoolean(r.offhand); buf.writeUtf(r.name, Naming.MAX_LENGTH * 4); },
                buf -> new Rename(buf.readBoolean(), buf.readUtf(Naming.MAX_LENGTH * 4)));

        public InteractionHand hand() { return offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND; }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Rename.TYPE, Rename.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) rename(player, msg.hand(), msg.name());
                })));
        NeoForge.EVENT_BUS.addListener(NameTags::onUse);
    }

    /** Sneak-use in the air clears the tag on the server; a plain use is the client's (it opens the screen). */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || !e.getItemStack().is(Items.NAME_TAG)) return;
        if (player.isShiftKeyDown()) rename(player, e.getHand(), "");
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /** Names the name tag in {@code hand} (a blank name clears it); returns whether a tag was there. */
    public static boolean rename(ServerPlayer player, InteractionHand hand, String raw) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.NAME_TAG)) return false;
        Naming.clean(raw).ifPresentOrElse(n -> stack.set(DataComponents.CUSTOM_NAME, Component.literal(n)),
                () -> stack.remove(DataComponents.CUSTOM_NAME));
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 1.2f);
        return true;
    }
}
