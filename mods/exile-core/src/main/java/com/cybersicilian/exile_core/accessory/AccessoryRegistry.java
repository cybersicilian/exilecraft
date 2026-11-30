package com.cybersicilian.exile_core.accessory;

import com.cybersicilian.exile.rules.accessory.Mirrors;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Accessories (design: Accessories): the generic pool ({@link AccessoryPool}), combinations
 * ({@link AccessoryComboRecipe}, {@link Fused}) and the link a worn part keeps to its combined accessory. The
 * accessory mod's side (slots, wearing parts) is {@code compat/CuriosPool} and {@code compat/CuriosFusedMirrors}.
 */
public final class AccessoryRegistry {
    private AccessoryRegistry() {}

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    private static final Codec<Mirrors.Link> LINK_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("slot").forGetter(Mirrors.Link::slot),
            Codec.INT.fieldOf("part").forGetter(Mirrors.Link::part),
            Codec.LONG.fieldOf("stamp").forGetter(Mirrors.Link::stamp)
    ).apply(i, Mirrors.Link::new));
    private static final StreamCodec<io.netty.buffer.ByteBuf, Mirrors.Link> LINK_STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Mirrors.Link::slot, ByteBufCodecs.VAR_INT, Mirrors.Link::part,
            ByteBufCodecs.VAR_LONG, Mirrors.Link::stamp, Mirrors.Link::new);

    /** What a combined accessory holds. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Fused>> FUSED =
            COMPONENTS.registerComponentType("fused", b -> b.persistent(Fused.CODEC).networkSynchronized(Fused.STREAM_CODEC));
    /** On a worn part only (never in an inventory): which combined accessory it is a mirror of. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Mirrors.Link>> MIRROR =
            COMPONENTS.registerComponentType("mirror_of", b -> b.persistent(LINK_CODEC).networkSynchronized(LINK_STREAM));
    public static final DeferredHolder<RecipeSerializer<?>, AccessoryComboRecipe.Serializer> COMBO =
            SERIALIZERS.register("accessory_combo", AccessoryComboRecipe.Serializer::new);

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        NeoForge.EVENT_BUS.addListener(AccessoryRegistry::tooltip);
        NeoForge.EVENT_BUS.addListener(ArmorSlots::use);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(AccessoryGameTest.class));
    }

    /** A combined accessory says what it is and lists what it holds, under its name. */
    private static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Fused fused = stack.get(FUSED.get());
        if (fused == null) return;
        List<Component> lines = event.getToolTip();
        int at = Math.min(1, lines.size());
        lines.add(at++, Component.translatable("tooltip.exile_core.combo", Fused.name(fused.combo()))
                .withStyle(ChatFormatting.GOLD));
        for (ItemStack part : fused.parts()) {
            lines.add(at++, Component.translatable("tooltip.exile_core.combo.part", part.getHoverName())
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
