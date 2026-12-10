package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile_core.compat.astikor.SeedDrills;
import com.jusipat.astikorcartsredux.AstikorCartsRedux;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import com.jusipat.astikorcartsredux.entity.SeedDrillEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The seed drill holds its seed over spent soil ({@link SeedDrills}, #912), and says so once a second at most. */
@Mixin(value = SeedDrillEntity.class, remap = false)
abstract class SeedDrillSoilMixin {
    @Unique
    private long exile$toldAt = Long.MIN_VALUE;

    @Inject(method = "tryPlaceCrop", at = @At("HEAD"), cancellable = true)
    private void exile$readSoil(ItemStack seed, BlockPos pos, Level level, int slot, CallbackInfoReturnable<Boolean> cir) {
        if (!(level instanceof ServerLevel server) || !seed.is(AstikorCartsRedux.SEED_DRILL_PLANTABLE)
                || !(seed.getItem() instanceof BlockItem item) || !level.getBlockState(pos).isAir()) return;
        if (SeedDrills.sows(server, pos, item.getBlock().defaultBlockState())) return;
        cir.setReturnValue(false);
        long now = level.getGameTime();
        if (now - exile$toldAt < 20) return;
        exile$toldAt = now;
        SeedDrills.tell((AbstractDrawnEntity) (Object) this, pos.below());
    }
}
