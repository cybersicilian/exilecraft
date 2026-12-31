package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.ExileCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One compare-and-write on the held stack. No inventory contents, coordinates or skill awards come from the client. */
public record LogicChoice(int slot, int size, LogicCard before, LogicCard after) implements CustomPacketPayload {
    private static final Type<LogicChoice> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            ExileCore.MODID, "logic_choice"));
    static final StreamCodec<ByteBuf, LogicChoice> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LogicChoice::slot, ByteBufCodecs.VAR_INT, LogicChoice::size,
            DeckItems.LOGIC_STREAM, LogicChoice::before, DeckItems.LOGIC_STREAM, LogicChoice::after, LogicChoice::new);

    @Override public Type<LogicChoice> type() { return TYPE; }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1")
                .playToServer(TYPE, CODEC, (choice, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) choice.apply(player);
                })));
    }

    public static int heldSlot(Player player, InteractionHand hand) {
        return hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : player.getInventory().selected;
    }

    boolean apply(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu
                || before.equals(after) || !before.canWrite(after)) return false;
        InteractionHand hand = slot == Inventory.SLOT_OFFHAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack held = player.getItemInHand(hand);
        if (heldSlot(player, hand) != slot || !held.is(DeckItems.LOGIC_CARD.get()) || held.getCount() != size
                || !before.equals(held.get(DeckItems.LOGIC.get())) || !DeckLaying.atBench(player)) return false;
        LogicCardWriting.write(player, held, after);
        return true;
    }
}
