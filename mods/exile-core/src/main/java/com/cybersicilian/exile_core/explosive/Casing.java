package com.cybersicilian.exile_core.explosive;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/**
 * How a thrown charge travels, carried on the stack ({@link Explosives#CASING}), so every charge comes in all three
 * and one item serves them: plain rolls to a stop, sticky (a binder smeared on) holds to the first block or creature it
 * touches, bouncy (a rubber shell) keeps bouncing. A stack with no casing is plain.
 */
public enum Casing implements StringRepresentable {
    PLAIN, STICKY, BOUNCY;

    public static final Codec<Casing> CODEC = StringRepresentable.fromEnum(Casing::values);
    public static final StreamCodec<ByteBuf, Casing> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Casing of(ItemStack stack) {
        return stack.getOrDefault(Explosives.CASING.get(), PLAIN);
    }
}
