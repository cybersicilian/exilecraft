package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.tank.TankFormation;
import net.minecraft.world.item.context.BlockPlaceContext;
import com.cybersicilian.exile_core.compat.create.tank.TierTankBlock;
import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.tank.FluidTankItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Create's placement code has two copper-specific constants. Keep the ordinary
 * and creative paths intact, including the native wrench and wide-layer placement. */
@Mixin(value = FluidTankItem.class, remap = false)
abstract class TankPlacementMixin {
    @ModifyExpressionValue(method = "updateCustomBlockEntityTag", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;getCapacityMultiplier()I"),
            require = 1)
    private int exile$perBlock(int standard, @Local(argsOnly = true) ItemStack stack) {
        if (!(((FluidTankItem) (Object) this).getBlock() instanceof TierTankBlock block)) return standard;
        int capacity = block.grade().perBlock();
        var saved = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        // Keep a previously paid share after a server rating reduction. The restored
        // controller refuses fills and joins until the excess has been withdrawn.
        return saved == null ? capacity : Math.max(capacity, saved.copyTag().getInt("ExileTankShare"));
    }

    /** A top or bottom click may still place a single neighboring block.
     * Never spend a whole layer on an isolated or height-limited controller. */
    @ModifyExpressionValue(method = "tryMultiPlace", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;getControllerBE()" +
                    "Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;"), require = 1)
    private FluidTankBlockEntity exile$roomForLayer(FluidTankBlockEntity owner,
                                                    @Local(argsOnly = true) BlockPlaceContext context) {
        if (owner instanceof TierTankEntity tank && !TankFormation.acceptsLayer(tank, context.getClickedFace()))
            return null;
        return owner;
    }

    @ModifyArg(method = "tryMultiPlace", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/api/connectivity/ConnectivityHandler;partAt(" +
            "Lnet/minecraft/world/level/block/entity/BlockEntityType;" +
            "Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)" +
            "Lnet/minecraft/world/level/block/entity/BlockEntity;"), index = 0, require = 1)
    private BlockEntityType<?> exile$matchingLayer(BlockEntityType<?> standard) {
        return ((FluidTankItem) (Object) this).getBlock() instanceof TierTankBlock block
                ? block.getBlockEntityType() : standard;
    }
}
