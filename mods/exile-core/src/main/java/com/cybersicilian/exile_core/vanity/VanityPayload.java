package com.cybersicilian.exile_core.vanity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Server to client: what a player shows in their vanity places, for everyone who can see them. */
public record VanityPayload(int entity, List<ItemStack> stacks) implements CustomPacketPayload {
    public static final Type<VanityPayload> TYPE = new Type<>(Vanity.id("vanity"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VanityPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VanityPayload::entity,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), VanityPayload::stacks,
            VanityPayload::new);

    public static VanityPayload of(Player p) {
        return new VanityPayload(p.getId(), new ArrayList<>(p.getData(Vanity.ITEMS.get()).all()));
    }

    /** On the client: store the stacks on that player's entity, where the renderers read them. */
    void apply(Player self) {
        Entity e = self.level().getEntity(entity);
        if (!(e instanceof Player p) || p == self) return;
        VanityItems items = p.getData(Vanity.ITEMS.get());
        for (int i = 0; i < Math.min(items.size(), stacks.size()); i++) items.set(i, stacks.get(i));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
