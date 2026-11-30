package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FoodFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cold tanks spoil slower (#1051): a Create fluid tank's controller, on its lazy tick, settles the food fluid it holds
 * for the room it stands in ({@link FoodFluids#keep}, at most once a day). Only vanilla and NeoForge types are named;
 * Pseudo, {@code require = 0}: skipped without Create.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.tank.FluidTankBlockEntity", remap = false)
abstract class CreateTankKeepMixin extends BlockEntity {
    @Shadow protected FluidTank tankInventory;

    private CreateTankKeepMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Shadow public abstract boolean isController();

    @Inject(method = "lazyTick", at = @At("TAIL"), require = 0)
    private void exile$keep(CallbackInfo ci) {
        if (tankInventory != null && isController()) FoodFluids.keep(this, tankInventory.getFluid());
    }
}
