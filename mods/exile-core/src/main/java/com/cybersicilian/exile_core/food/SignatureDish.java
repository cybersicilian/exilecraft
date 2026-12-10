package com.cybersicilian.exile_core.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A dish's own table effects, chosen by its cook (#1822, Cooking's Hearth branch). A Signature Dish cook's signature
 * dish carries its name (from the recipe book on the Cook's Table's shelf) and the effect chosen on the kitchen's
 * panel; a Master Chef's carries two. Eaten, these replace the food row's table effect ({@link FoodEvents}). A Master
 * Chef's other dishes carry no name ({@code name} empty) and their own effect plus the kitchen's chosen one. Set at the
 * kitchen by {@code kitchen.Signature}.
 */
public record SignatureDish(String name, List<String> effects, float minutes) {
    /** The longest name a dish takes from its book. */
    public static final int MAX_NAME = 32;

    public static final Codec<SignatureDish> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("name", "").forGetter(SignatureDish::name),
            Codec.STRING.listOf().fieldOf("effects").forGetter(SignatureDish::effects),
            Codec.FLOAT.optionalFieldOf("minutes", 10f).forGetter(SignatureDish::minutes)
    ).apply(i, SignatureDish::new));

    public static final StreamCodec<ByteBuf, SignatureDish> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public SignatureDish {
        name = name.strip();
        if (name.length() > MAX_NAME) name = name.substring(0, MAX_NAME).strip();
        effects = List.copyOf(effects);
    }

    /** Whether the cook named it: a signature dish, not only a Master Chef's second effect. */
    public boolean named() { return !name.isEmpty(); }
}
