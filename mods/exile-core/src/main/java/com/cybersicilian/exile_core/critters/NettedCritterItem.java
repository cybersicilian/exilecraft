package com.cybersicilian.exile_core.critters;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * A butterfly net holding a critter that isn't one of Bok's butterflies ({@link CritterNet}). It is named and drawn as
 * the net it was (Bok's full net), with the critter on the tooltip as Bok's nets show theirs. Use lets it go and gives
 * the net back; with a jar, cage or water bucket in the other hand, the critter goes into it.
 */
public final class NettedCritterItem extends Item {
    /** The critter as it was saved when caught, its name for the tooltip, and the empty net to give back. */
    public record Netted(CustomData entity, Component name, ItemStack net) {
        public static final Codec<Netted> CODEC = RecordCodecBuilder.create(i -> i.group(
                CustomData.CODEC.fieldOf("entity").forGetter(Netted::entity),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(Netted::name),
                ItemStack.CODEC.fieldOf("net").forGetter(Netted::net)).apply(i, Netted::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Netted> STREAM = StreamCodec.composite(
                CustomData.STREAM_CODEC, Netted::entity,
                ComponentSerialization.STREAM_CODEC, Netted::name,
                ItemStack.STREAM_CODEC, Netted::net,
                Netted::new);

        // ItemStack has no value equality; components need it to compare and stack.
        @Override
        public boolean equals(Object o) {
            return o instanceof Netted n && entity.equals(n.entity) && name.equals(n.name) && ItemStack.matches(net, n.net);
        }

        @Override
        public int hashCode() {
            return Objects.hash(entity, name, ItemStack.hashItemAndComponents(net));
        }
    }

    public NettedCritterItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Netted netted = stack.get(CritterNet.NETTED.get());
        return netted != null ? netted.net().getHoverName() : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Netted netted = stack.get(CritterNet.NETTED.get());
        if (netted != null) lines.add(netted.name().copy().withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.exile_core.netted_critter.use").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.getItemInHand(hand).has(CritterNet.NETTED.get())) return InteractionResultHolder.pass(player.getItemInHand(hand));
        if (player instanceof ServerPlayer sp) CritterNet.release(sp, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
