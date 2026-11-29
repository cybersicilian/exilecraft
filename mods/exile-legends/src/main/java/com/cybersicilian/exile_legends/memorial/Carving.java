package com.cybersicilian.exile_legends.memorial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A memorial's carving as an item component ({@code exile_legends:carving}), so a carved memorial that is broken
 * and set up somewhere else keeps its words.
 */
public record Carving(long entryId, String text, String carver) {
    public static final Codec<Carving> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("entry").forGetter(Carving::entryId),
            Codec.STRING.fieldOf("text").forGetter(Carving::text),
            Codec.STRING.optionalFieldOf("carver", "").forGetter(Carving::carver)
    ).apply(i, Carving::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Carving> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
