package com.cybersicilian.exile_core.pickpocket;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The owner's mark on a lifted item (#1430): whose pocket it came out of, so the law (#1427) and its owner can tell it
 * was theirs. Clean Hands ({@code pickpocketing.clean_hands}) lifts without it.
 *
 * @param owner the mark's UUID (a townsperson, a mob)
 * @param name  what the owner was called when it was lifted, for the tooltip
 */
public record LiftedMark(UUID owner, String name) {
    public static final Codec<LiftedMark> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(LiftedMark::owner),
            Codec.STRING.fieldOf("name").forGetter(LiftedMark::name)).apply(i, LiftedMark::new));
    public static final StreamCodec<ByteBuf, LiftedMark> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, LiftedMark::owner, ByteBufCodecs.STRING_UTF8, LiftedMark::name, LiftedMark::new);

    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LiftedMark>> TYPE =
            COMPONENTS.registerComponentType("lifted_from", b -> b.persistent(CODEC).networkSynchronized(STREAM_CODEC));

    static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(LiftedMark::tooltip);
    }

    /** Marks {@code stack} as {@code owner}'s. */
    static void mark(ItemStack stack, UUID owner, String name) {
        stack.set(TYPE.get(), new LiftedMark(owner, name));
    }

    private static void tooltip(ItemTooltipEvent e) {
        LiftedMark m = e.getItemStack().get(TYPE.get());
        if (m != null) e.getToolTip().add(Component.translatableWithFallback("tooltip.exile_core.lifted_from",
                "Bears %s's mark", m.name()).withStyle(net.minecraft.ChatFormatting.DARK_RED));
    }
}
