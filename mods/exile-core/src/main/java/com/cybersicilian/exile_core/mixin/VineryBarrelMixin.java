package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.Vessels;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Making wine trains Cooking, as the keg's ferments do ({@link KegFermentingMixin}, #572). Vinery's fermentation barrel
 * calls its private {@code craft} once per finished wine, which lands in output slot 5; that bottle goes to
 * {@link Vessels#batchDone}, crediting the barrel's brewer. Only vanilla types are named, so Exile Core needs no compile
 * dependency. Pseudo: skipped without Vinery; {@code require = 0} so a renamed method only loses the XP.
 */
@Pseudo
@Mixin(targets = "net.satisfy.vinery.core.block.entity.FermentationBarrelBlockEntity")
abstract class VineryBarrelMixin extends BlockEntity {
    private static final int OUTPUT_SLOT = 5;

    private VineryBarrelMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "craft", at = @At("TAIL"), require = 0)
    private void exile$wineMade(CallbackInfo ci) {
        if (level == null || level.isClientSide() || !((Object) this instanceof Container barrel)) return;
        Vessels.batchDone(this, barrel.getItem(OUTPUT_SLOT).copyWithCount(1), NicheMakes.FERMENT);
    }
}
