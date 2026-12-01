package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * A wearable dye's kind: an entry of the synced datapack registry {@code exile_core:dye_kind}, one file per kind in
 * {@code data/<ns>/exile_core/dye_kind/}, written by {@code tools/progression/gen_dyes.py} (its docstring is the
 * schema). The name is English, shown as the vial's name; the colours are the palette, six hex digits each.
 */
public record DyeKind(String name, DyeProgram program, List<Integer> colours, int act, Optional<Reads> reads) {
    /** The most colours a palette may hold: the shader's palette uniform has room for this many. */
    public static final int MAX_COLOURS = 8;

    public static final ResourceKey<Registry<DyeKind>> REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dye_kind"));

    /** What a status dye's colour reads from its wearer. */
    public enum Reads implements StringRepresentable {
        HEALTH, DEPTH, HOUR, WARMTH, SPEED;

        public static final Codec<Reads> CODEC = StringRepresentable.fromEnum(Reads::values);

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final Codec<Integer> HEX = Codec.STRING.comapFlatMap(DyeKind::hex, c -> String.format(Locale.ROOT, "%06x", c));

    public static final Codec<DyeKind> CODEC = RecordCodecBuilder.<DyeKind>create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(DyeKind::name),
            DyeProgram.CODEC.fieldOf("program").forGetter(DyeKind::program),
            HEX.listOf().fieldOf("colours").forGetter(DyeKind::colours),
            Codec.INT.optionalFieldOf("act", 0).forGetter(DyeKind::act),
            Reads.CODEC.optionalFieldOf("reads").forGetter(DyeKind::reads)).apply(i, DyeKind::new)).validate(DyeKind::check);

    /** An item component's reference to a kind (an id in the registry). */
    public static final Codec<Holder<DyeKind>> HOLDER_CODEC = RegistryFixedCodec.create(REGISTRY);
    public static final StreamCodec<RegistryFriendlyByteBuf, Holder<DyeKind>> HOLDER_STREAM_CODEC = ByteBufCodecs.holderRegistry(REGISTRY);

    public DyeKind {
        colours = List.copyOf(colours);
    }

    /** Palette colour {@code i} as 0xRRGGBB, the last one repeating past the end. */
    public int colour(int i) { return colours.get(Math.min(i, colours.size() - 1)); }

    private static DataResult<DyeKind> check(DyeKind k) {
        if (k.colours.isEmpty() || k.colours.size() > MAX_COLOURS) {
            return DataResult.error(() -> k.name + ": 1 to " + MAX_COLOURS + " colours, not " + k.colours.size());
        }
        if ((k.program == DyeProgram.STATUS) != k.reads.isPresent()) {
            return DataResult.error(() -> k.name + ": a status dye, and only one, names what it reads");
        }
        return DataResult.success(k);
    }

    private static DataResult<Integer> hex(String s) {
        if (s.length() != 6) return DataResult.error(() -> "colour '" + s + "' is not six hex digits");
        try {
            return DataResult.success(Integer.parseInt(s, 16));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "colour '" + s + "' is not six hex digits");
        }
    }
}
