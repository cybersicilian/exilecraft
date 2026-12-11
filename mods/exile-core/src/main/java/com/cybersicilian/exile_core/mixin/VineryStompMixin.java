package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stomping grapes trains Cooking (#853), as the fermentation barrel does ({@link VineryBarrelMixin}). Vinery's
 * grapevine pot counts stomps in {@code fallOn}; the stomp that turns the grapes to juice pays the stomper through
 * {@link Cooking#dishCooked}, keyed by the pot so the first batch counts as a first, and fires {@code exile_core:stomp}
 * for the progression (Fields' The vineyard, #907). Pseudo and {@code require = 0}: skipped without Vinery, and a
 * renamed method only loses the XP and the trigger.
 */
@Pseudo
@Mixin(targets = "net.satisfy.vinery.core.block.GrapevinePotBlock")
abstract class VineryStompMixin {
    private static final double STOMP_XP = 3.0;

    @Shadow
    public static boolean canTakeJuice(BlockState state) { throw new AssertionError(); }

    @Inject(method = "fallOn", at = @At("TAIL"), require = 0)
    private void exile$stomped(Level level, BlockState before, BlockPos pos, Entity entity, float distance, CallbackInfo ci) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer stomper) || canTakeJuice(before)) return;
        BlockState after = level.getBlockState(pos);
        if (!canTakeJuice(after)) return;
        Cooking.dishCooked(stomper, new ItemStack(after.getBlock()), level, STOMP_XP);
        ExileHints.fire(stomper, "exile_core:stomp", after);
    }
}
