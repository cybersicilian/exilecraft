package com.cybersicilian.exile_legends.calling;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The {@code exile_legends:relic} component: what a called maker made. {@code depicts} is the Chronicle line it
 * shows, {@code entry} that line's id, {@code trait} its one verb (see {@link RelicVerbs}).
 */
public record Relic(String name, String maker, String depicts, long entry, String trait, long day) {
    public static final Codec<Relic> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(Relic::name),
            Codec.STRING.optionalFieldOf("maker", "").forGetter(Relic::maker),
            Codec.STRING.optionalFieldOf("depicts", "").forGetter(Relic::depicts),
            Codec.LONG.optionalFieldOf("entry", 0L).forGetter(Relic::entry),
            Codec.STRING.optionalFieldOf("trait", "remembrance").forGetter(Relic::trait),
            Codec.LONG.optionalFieldOf("day", 0L).forGetter(Relic::day)
    ).apply(i, Relic::new));
    public static final StreamCodec<ByteBuf, Relic> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);
}
