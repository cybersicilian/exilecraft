package com.cybersicilian.exile_wilderness.world.noise;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Plinth;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Shape;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A cavern carved into a terrain's density, with an optional plinth standing in it ({@code exile_wilderness:hollow};
 * the geometry is {@link HollowShape}). Below the dimension's sea level the cavern fills with the default fluid, as any
 * cave there does. The Core's Hearth and the plinth under Kaplan's Keep are one (docs/bosses/23-kaplan.md); the shape
 * is general and names no structure.
 *
 * <pre>{"type": "exile_wilderness:hollow", "argument": ..., "x", "z", "radius", "centre_y", "height", "floor",
 *  "squareness" (2), "edge" (16), "plinth": {"area": {min_x, max_x, min_z, max_z}, "top", "talus" (0), "edge" (4),
 *  "wells": [rects]}}</pre>
 */
public record Hollow(DensityFunction argument, Shape shape) implements DensityFunction {
    static final Codec<Rect> RECT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("min_x").forGetter(Rect::minX),
            Codec.INT.fieldOf("max_x").forGetter(Rect::maxX),
            Codec.INT.fieldOf("min_z").forGetter(Rect::minZ),
            Codec.INT.fieldOf("max_z").forGetter(Rect::maxZ)
    ).apply(i, Rect::new));

    static final Codec<Plinth> PLINTH = RecordCodecBuilder.create(i -> i.group(
            RECT.fieldOf("area").forGetter(Plinth::area),
            Codec.INT.fieldOf("top").forGetter(Plinth::top),
            Codec.DOUBLE.optionalFieldOf("talus", 0.0).forGetter(Plinth::talus),
            Codec.DOUBLE.optionalFieldOf("edge", 4.0).forGetter(Plinth::edge),
            RECT.listOf().optionalFieldOf("wells", List.of()).forGetter(Plinth::wells)
    ).apply(i, Plinth::new));

    /** The shape's fields, for any density function that carves one (Thanok's cavern, #2267). */
    public static final MapCodec<Shape> SHAPE = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("x").forGetter(Shape::x),
            Codec.INT.fieldOf("z").forGetter(Shape::z),
            Codec.DOUBLE.fieldOf("radius").forGetter(Shape::radius),
            Codec.INT.fieldOf("centre_y").forGetter(Shape::centreY),
            Codec.DOUBLE.fieldOf("height").forGetter(Shape::height),
            Codec.INT.fieldOf("floor").forGetter(Shape::floor),
            Codec.DOUBLE.optionalFieldOf("squareness", 2.0).forGetter(Shape::squareness),
            Codec.DOUBLE.optionalFieldOf("edge", 16.0).forGetter(Shape::edge),
            PLINTH.optionalFieldOf("plinth").forGetter(Shape::plinth)
    ).apply(i, Shape::new));

    public static final MapCodec<Hollow> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(Hollow::argument),
            SHAPE.forGetter(Hollow::shape)
    ).apply(i, Hollow::new));
    public static final KeyDispatchDataCodec<Hollow> CODEC = KeyDispatchDataCodec.of(DATA);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("hollow", () -> DATA);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    @Override
    public double compute(FunctionContext ctx) {
        return shape.apply(ctx.blockX(), ctx.blockY(), ctx.blockZ(), argument.compute(ctx));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        argument.fillArray(array, provider);
        for (int i = 0; i < array.length; i++) {
            FunctionContext c = provider.forIndex(i);
            array[i] = shape.apply(c.blockX(), c.blockY(), c.blockZ(), array[i]);
        }
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Hollow(argument.mapAll(visitor), shape));
    }

    @Override
    public double minValue() {
        return shape.minValue(argument.minValue());
    }

    @Override
    public double maxValue() {
        return Math.max(argument.maxValue(), 1.0);
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
