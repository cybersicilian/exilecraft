package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.ExactVariant;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockStateModelLoader.class)
abstract class ExactVariantMixin {
    @Unique private static final boolean exile$exact =
            Boolean.parseBoolean(System.getProperty("exilecraft.optimize.exactVariants", "true"));

    @ModifyReturnValue(method = "predicate", at = @At("RETURN"), require = 0, allow = 1)
    private static Predicate<BlockState> exile$select(Predicate<BlockState> original,
            StateDefinition<Block, BlockState> definition, String key,
            @Local Map<Property<?>, Comparable<?>> parsed) {
        return exile$exact ? ExactVariant.select(definition, parsed, original) : original;
    }

    @WrapOperation(method = "lambda$loadBlockStateDefinitions$8", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private Stream<BlockState> exile$single(Stream<BlockState> stream, Predicate<BlockState> predicate,
            Operation<Stream<BlockState>> original, @Local(argsOnly = true, ordinal = 0) List<BlockState> states) {
        if (predicate instanceof ExactVariant<BlockState> exact && states == exact.states())
            return Stream.of(exact.selected());
        return original.call(stream, predicate);
    }
}
