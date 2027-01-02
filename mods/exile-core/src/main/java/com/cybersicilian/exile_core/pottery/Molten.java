package com.cybersicilian.exile_core.pottery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Molten metal held in a crucible (item data, and the crucible block's contents): one fluid, in mB (frameworks:
 * an ingot is 90 mB, a nugget 10). The fluid is a concrete id such as {@code tconstruct:molten_copper}; recipes
 * that take it name its {@code #c:molten_*} tag.
 */
public record Molten(ResourceLocation fluid, int amount, int heat, boolean frozen) {
    public static final int HOT = 600;

    public Molten(ResourceLocation fluid, int amount) {
        this(fluid, amount, HOT, false);
    }

    public Molten {
        heat = Math.clamp(heat, 0, HOT);
        frozen = heat == 0 || (frozen && heat < HOT);
    }

    /** A frozen batch must finish remelting before it can flow again. */
    public Molten advance(boolean fired, int ticks) {
        return new Molten(fluid, amount, heat + (fired ? 2 : -1) * ticks, frozen);
    }

    public Molten portion(int volume) {
        return new Molten(fluid, volume, heat, frozen);
    }

    public static final Codec<Molten> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("fluid").forGetter(Molten::fluid),
            Codec.INT.fieldOf("amount").forGetter(Molten::amount),
            Codec.INT.optionalFieldOf("heat", HOT).forGetter(Molten::heat),
            Codec.BOOL.optionalFieldOf("frozen", false).forGetter(Molten::frozen)
    ).apply(i, Molten::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Molten> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    /** The fluid's own name ("Molten Copper"), or its id when the fluid is gone. */
    public static Component fluidName(ResourceLocation fluid) {
        if (fluid != null && BuiltInRegistries.FLUID.containsKey(fluid)) {
            return BuiltInRegistries.FLUID.get(fluid).getFluidType().getDescription();
        }
        return Component.literal(String.valueOf(fluid));
    }

    /** A rough colour for the molten surface the renderers draw (ARGB). */
    public static int colour(ResourceLocation fluid) {
        String p = fluid == null ? "" : fluid.getPath();
        if (p.contains("tin")) return 0xF0E8E0D0;
        if (p.contains("gold")) return 0xF0FFD040;
        if (p.contains("lead")) return 0xF0C0B0D0;
        return 0xF0FF8030; // copper and the rest: a hot orange
    }
}
