package com.cybersicilian.exile_core.mixin.compat.harvest;

import com.cybersicilian.exile_core.event.HarvestEvents;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** RightClickHarvest 4.7.2 runs its replant even on a seedless roll. Keep its permissions and other harvest modes. */
@Pseudo
@Mixin(targets = "io.github.jamalam360.rightclickharvest.RightClickHarvest", remap = false)
abstract class ReplantMixin {
    @WrapOperation(method = "completeHarvest", at = @At(value = "INVOKE",
            target = "Lio/github/jamalam360/rightclickharvest/RightClickHarvest;dropStacks("
                    + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Z)V"),
            require = 1, allow = 1)
    private static void exile$harvest(BlockState state, ServerLevel level, BlockPos pos, Entity who, ItemStack tool,
                                      boolean pay, Operation<Void> original, @Share("unpaid") LocalBooleanRef unpaid) {
        if (!pay || !(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) {
            original.call(state, level, pos, who, tool, pay);
            return;
        }
        // A hanging fruit isn't a field. Its pick-block can even be vanilla wheat seed.
        if (state.is(HarvestEvents.REGROWS)) {
            original.call(state, level, pos, who, tool, false);
            return;
        }
        ItemStack seed = crop.getCloneItemStack(level, pos, state);
        if (seed.isEmpty()) {
            original.call(state, level, pos, who, tool, pay);
            return;
        }
        var drops = Block.getDrops(state, level, pos, null, who, tool);
        unpaid.set(!HarvestEvents.reserveSeed(drops, seed));
        for (ItemStack drop : drops) if (!drop.isEmpty()) Block.popResource(level, pos, drop);
        state.spawnAfterBreak(level, pos, tool, true);
        if (unpaid.get() && level.getBlockState(pos) == state) level.destroyBlock(pos, false, who);
    }

    @WrapWithCondition(method = "completeHarvest", at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V"),
            require = 1, allow = 1)
    private static boolean exile$replant(Runnable action, @Share("unpaid") LocalBooleanRef unpaid) {
        return !unpaid.get();
    }
}
