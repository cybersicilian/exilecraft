package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.CompactBench;
import earth.terrarium.handcrafted.common.blocks.BenchBlock;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import earth.terrarium.handcrafted.common.utils.InteractionUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = BenchBlock.class, remap = false)
abstract class BenchBlockMixin {
    @Redirect(method = "createBlockStateDefinition", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/StateDefinition$Builder;add([Lnet/minecraft/world/level/block/state/properties/Property;)Lnet/minecraft/world/level/block/state/StateDefinition$Builder;"))
    private StateDefinition.Builder<Block, BlockState> exile$colorProperty(StateDefinition.Builder<Block, BlockState> builder,
            Property<?>[] properties) {
        return (Object) this instanceof CompactBench ? builder : builder.add(properties);
    }

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;",
            ordinal = 1))
    private <T extends Comparable<T>> Object exile$initialColor(BlockState state, Property<T> property, T value) {
        return (Object) this instanceof CompactBench ? state : state.setValue(property, value);
    }

    @Redirect(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Learth/terrarium/handcrafted/common/utils/InteractionUtils;interactOptionalCushion(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/properties/EnumProperty;)Lnet/minecraft/world/ItemInteractionResult;"))
    private ItemInteractionResult exile$useCushion(BlockState state, Level level, BlockPos pos, Player player,
            ItemStack held, EnumProperty<OptionalColorProperty> color) {
        return state.getBlock() instanceof CompactBench ? CompactBench.useCushion(state, level, pos, player, held)
                : InteractionUtils.interactOptionalCushion(state, level, pos, player, held, color);
    }

    @Redirect(method = "onRemove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;"))
    private Comparable<?> exile$dropColor(BlockState state, Property<?> property,
            BlockState oldState, Level level, BlockPos pos, BlockState newState, boolean piston) {
        return state.getBlock() instanceof CompactBench
                ? (piston ? OptionalColorProperty.NONE : CompactBench.color(level, pos)) : state.getValue(property);
    }
}
