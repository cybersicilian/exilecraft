package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.BasinCooking;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Who loaded a basin (#2924, {@link BasinCooking}): a player using a held item on it, or an item a player threw that
 * lands in it. They cook what its mixer or press makes next.
 */
@Mixin(value = BasinBlock.class, remap = false)
abstract class BasinLoadMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void exile$loadedByHand(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                    InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (stack.isEmpty() || !(player instanceof ServerPlayer sp)) return;
        if (level.getBlockEntity(pos) instanceof BasinBlockEntity basin) BasinCooking.loaded(basin, sp);
    }

    @Inject(method = "updateEntityAfterFallOn", at = @At("HEAD"))
    private void exile$loadedByThrow(BlockGetter world, Entity entity, CallbackInfo ci) {
        if (!(entity instanceof ItemEntity item) || !(item.getOwner() instanceof ServerPlayer sp)) return;
        if (world.getBlockEntity(entity.blockPosition()) instanceof BasinBlockEntity basin) BasinCooking.loaded(basin, sp);
    }
}
