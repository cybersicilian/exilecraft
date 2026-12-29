package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.DeferredStateCodec;
import com.google.common.collect.ImmutableSortedMap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StateDefinition.class, remap = false)
abstract class StateCodecsMixin {
    @Shadow @Final private Object owner;
    @Shadow @Final private ImmutableSortedMap<String, Property<?>> propertiesByName;

    @Shadow private static <S extends StateHolder<?, S>, T extends Comparable<T>> MapCodec<S>
    appendPropertyCodec(MapCodec<S> seed, Supplier<S> defaults, String key, Property<T> property) {
        throw new AssertionError();
    }

    @Redirect(method = "<init>", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/StateDefinition;"
                    + "appendPropertyCodec(Lcom/mojang/serialization/MapCodec;Ljava/util/function/Supplier;"
                    + "Ljava/lang/String;Lnet/minecraft/world/level/block/state/properties/Property;)"
                    + "Lcom/mojang/serialization/MapCodec;"))
    private <S extends StateHolder<?, S>> MapCodec<S> exile$delayCodec(
            MapCodec<S> seed, Supplier<S> defaults, String key, Property<?> property) {
        if (seed instanceof DeferredStateCodec<?>) return seed;
        var layout = propertiesByName;
        if (!(owner instanceof Block) || key != layout.firstKey())
            return appendPropertyCodec(seed, defaults, key, property);
        // A custom property may override valueCodec(). Keep the entire original sequence in that case.
        for (var value : layout.values()) {
            Class<?> type = value.getClass();
            if (type != BooleanProperty.class && type != IntegerProperty.class
                    && type != DirectionProperty.class && type != EnumProperty.class)
                return appendPropertyCodec(seed, defaults, key, property);
        }
        return new DeferredStateCodec<>(() -> {
            var local = new DeferredStateCodec.Defaults<>(defaults);
            MapCodec<S> chain = seed;
            for (var entry : layout.entrySet())
                chain = appendPropertyCodec(chain, local, entry.getKey(), entry.getValue());
            return chain;
        });
    }

    @Redirect(method = "appendPropertyCodec", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;"
                    + "fieldOf(Ljava/lang/String;)Lcom/mojang/serialization/MapCodec;"))
    private static <T> MapCodec<T> exile$shareField(Codec<T> codec, String name, MapCodec<?> seed,
                                                    Supplier<?> defaults, String key, Property<?> property) {
        if (defaults instanceof DeferredStateCodec.Defaults<?>)
            return DeferredStateCodec.field(property, codec, name);
        return codec.fieldOf(name);
    }

    @Redirect(method = "appendPropertyCodec", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/MapCodec;"
                    + "xmap(Ljava/util/function/Function;Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;"))
    private static <A, B> MapCodec<B> exile$mapState(MapCodec<A> pair, Function<A, B> read, Function<B, A> write,
                                                     MapCodec<?> seed, Supplier<?> defaults, String key, Property<?> property) {
        if (defaults instanceof DeferredStateCodec.Defaults<?>)
            return DeferredStateCodec.mapped(pair, read, write);
        return pair.xmap(read, write);
    }
}
