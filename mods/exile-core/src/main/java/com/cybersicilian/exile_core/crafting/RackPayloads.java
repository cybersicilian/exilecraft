package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The recipe-card rack's two messages: the cards a stump can make now (to the client), and the card picked (back). */
public final class RackPayloads {
    private RackPayloads() {}

    /** One card: the recipe, what it makes, and whether everything is in reach (else it is one ingredient short). */
    public record Card(ResourceLocation recipe, ItemStack result, boolean ready) {}

    /** Server to client: open the rack beside the stump at {@code pos}. */
    public record Cards(BlockPos pos, List<Card> cards) implements CustomPacketPayload {
        public static final Type<Cards> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rack_cards"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cards> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeVarInt(m.cards.size());
                    for (Card c : m.cards) {
                        buf.writeResourceLocation(c.recipe());
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, c.result());
                        buf.writeBoolean(c.ready());
                    }
                },
                buf -> {
                    BlockPos pos = buf.readBlockPos();
                    int n = buf.readVarInt();
                    List<Card> cards = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        cards.add(new Card(buf.readResourceLocation(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readBoolean()));
                    }
                    return new Cards(pos, cards);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: lay the card's ingredients out on the stump; {@code max} fills as many sets as you can afford. */
    public record Pick(BlockPos pos, ResourceLocation recipe, boolean max) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rack_pick"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pick> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeResourceLocation(m.recipe);
                    buf.writeBoolean(m.max);
                },
                buf -> new Pick(buf.readBlockPos(), buf.readResourceLocation(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
