package com.cybersicilian.exile.compat.mixin.tradingpost;

import com.cybersicilian.exile.compat.tradingpost.MarketHallPost;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fuzs' Trading Post opens only in a Market Hall and lists only the merchants in that hall ({@link MarketHallPost}).
 * The gate runs first; the merchant list it builds from its range is then cut to the hall's cells.
 */
@Pseudo
@Mixin(targets = "fuzs.tradingpost.world.level.block.TradingPostBlock", remap = false)
abstract class TradingPostHallMixin {
    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void exile$onlyInAMarketHall(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                                         CallbackInfoReturnable<InteractionResult> cir) {
        if (!level.isClientSide && !MarketHallPost.open(level, pos, player)) cir.setReturnValue(InteractionResult.CONSUME);
    }

    @ModifyVariable(method = "useWithoutItem", at = @At("STORE"), ordinal = 0)
    private List<Entity> exile$onlyTheHallsMerchants(List<Entity> traders) {
        return MarketHallPost.inHall(traders);
    }
}
