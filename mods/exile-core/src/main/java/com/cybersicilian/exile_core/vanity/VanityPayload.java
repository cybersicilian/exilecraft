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

/**
 * Server to client: what a player shows in their vanity places and which rows they hide, for everyone who can see them
 * (the owner takes only the hidden rows and the outfit worn from it: their menu syncs the stacks).
 */
public record VanityPayload(int entity, List<ItemStack> stacks, int hidden, int outfit) implements CustomPacketPayload {
    public static final Type<VanityPayload> TYPE = new Type<>(Vanity.id("vanity"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VanityPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VanityPayload::entity,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), VanityPayload::stacks,
            ByteBufCodecs.VAR_INT, VanityPayload::hidden,
            ByteBufCodecs.VAR_INT, VanityPayload::outfit,
            VanityPayload::new);

    public static VanityPayload of(Player p) {
        VanityItems items = p.getData(Vanity.ITEMS.get());
        return new VanityPayload(p.getId(), new ArrayList<>(items.all()), items.hiddenRows(), items.outfit());
    }

    /** On the client: store the stacks on that player's entity, where the renderers read them. */
    void apply(Player self) {
        Entity e = self.level().getEntity(entity);
        if (!(e instanceof Player p)) return;
        VanityItems items = p.getData(Vanity.ITEMS.get());
        items.hiddenRows(hidden);
        items.outfit(outfit);
        if (p == self) return;
        for (int i = 0; i < Math.min(items.size(), stacks.size()); i++) items.set(i, stacks.get(i));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
