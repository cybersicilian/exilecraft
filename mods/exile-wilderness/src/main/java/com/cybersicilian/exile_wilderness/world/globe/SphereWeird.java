package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions.WeirdScaledSampler.RarityValueMapper;

/**
 * Vanilla's {@code weird_scaled_sampler} (the spaghetti caves) read on a layer's ball: the noise at the block's place
 * on its shell divided by the rarity its input picks, as vanilla divides the block position. Registered as
 * {@code exile_wilderness:sphere_weird_scaled_sampler}.
 */
public record SphereWeird(DensityFunction input, NoiseHolder noise, RarityValueMapper rarity, double radius)
        implements DensityFunction {
    public static final MapCodec<SphereWeird> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(SphereWeird::input),
            NoiseHolder.CODEC.fieldOf("noise").forGetter(SphereWeird::noise),
            RarityValueMapper.CODEC.fieldOf("rarity_value_mapper").forGetter(SphereWeird::rarity),
            Codec.DOUBLE.fieldOf("sphere_radius").forGetter(SphereWeird::radius)
    ).apply(i, SphereWeird::new));
    public static final KeyDispatchDataCodec<SphereWeird> CODEC = KeyDispatchDataCodec.of(DATA);

    @Override
    public double compute(FunctionContext ctx) {
        return transform(ctx, input.compute(ctx));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        input.fillArray(array, provider);
        for (int i = 0; i < array.length; i++) {
            array[i] = transform(provider.forIndex(i), array[i]);
        }
    }

    private double transform(FunctionContext ctx, double value) {
        double scale = rarity.mapper.get(value);
        double[] p = SphereField.point(ctx.blockX(), ctx.blockZ(), radius);
        return scale * Math.abs(SphereField.sample(noise::getValue, p, radius, 1 / scale, ctx.blockY() / scale, 0, 0, 0));
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SphereWeird(input.mapAll(visitor), visitor.visitNoise(noise), rarity, radius));
    }

    @Override
    public double minValue() {
        return 0;
    }

    @Override
    public double maxValue() {
        return rarity.maxRarity * noise.maxValue();
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
