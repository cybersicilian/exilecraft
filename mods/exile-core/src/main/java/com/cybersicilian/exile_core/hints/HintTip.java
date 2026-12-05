package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile_core.ExileCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server to client: a hint about a diegetic process ({@code "tooltip": true} in its data), to stand in the world as a
 * card by the thing it tells of until the player has had time to read it (docs/feedback.md, "How a process is
 * taught"). Everyone near sees it too. The line is a translation key; the card's heading is the thing's name.
 */
public record HintTip(String text, Where where) implements CustomPacketPayload {
    public static final Type<HintTip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hint_tip"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HintTip> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, HintTip::text, Where.CODEC, HintTip::where, HintTip::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /**
     * What a card stands by: a block, or a creature (or player). {@code FREE} is only on the server: the card is sent
     * standing by its learner, and floats before them on their own screen.
     */
    public enum Kind { FREE, BLOCK, ENTITY }

    /** The thing a card stands by; {@code pos} counts for a block, {@code entity} (its network id) for a creature. */
    public record Anchor(Kind kind, BlockPos pos, int entity) {
        public static final Anchor FREE = new Anchor(Kind.FREE, BlockPos.ZERO, -1);
        static final StreamCodec<ByteBuf, Anchor> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, a -> a.kind().ordinal(), BlockPos.STREAM_CODEC, Anchor::pos,
                ByteBufCodecs.VAR_INT, Anchor::entity, (k, p, e) -> new Anchor(Kind.values()[Math.floorMod(k, Kind.values().length)], p, e));

        public static Anchor block(BlockPos pos) { return new Anchor(Kind.BLOCK, pos.immutable(), -1); }

        public static Anchor entity(Entity e) { return new Anchor(Kind.ENTITY, e.blockPosition(), e.getId()); }

        /** The thing itself: a creature is the same thing wherever it stood when the card was sent. */
        public Anchor thing() { return kind == Kind.ENTITY ? new Anchor(Kind.ENTITY, BlockPos.ZERO, entity) : this; }
    }

    /** Where a fired hint's card stands and the name written at its head (empty for none). */
    public record Where(Component title, Anchor at) {
        public static final Where NOWHERE = new Where(Component.empty(), Anchor.FREE);
        static final StreamCodec<RegistryFriendlyByteBuf, Where> CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC, Where::title, Anchor.CODEC, Where::at, Where::new);

        /** By a block, under its name. */
        public static Where of(BlockState state, BlockPos pos) { return new Where(state.getBlock().getName(), Anchor.block(pos)); }

        /** By a creature, under its name. */
        public static Where of(Entity e) { return new Where(e.getDisplayName(), Anchor.entity(e)); }

        /** Before the player, under the item's name (a thing picked up or made). */
        public static Where of(ItemStack stack) { return new Where(stack.getHoverName(), Anchor.FREE); }

        /** Before the player, under a heading of its own. */
        public static Where titled(Component title) { return new Where(title, Anchor.FREE); }
    }
}
