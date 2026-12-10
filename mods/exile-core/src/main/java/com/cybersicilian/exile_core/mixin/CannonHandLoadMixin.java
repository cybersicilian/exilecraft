package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.SkillActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.item.Item;

/**
 * A round, charge or cartridge put into an assembled Create Big Cannons cannon by hand (a breech taking it, the ram
 * rod on a mounted barrel) trains Siegecraft ({@link SkillActs#loadedCannon}, #915): the cannon's contraption took the
 * click and the hand held one of CBC's own items. An empty hand (sitting at the cannon) pays nothing. Only vanilla
 * types are named; Pseudo and {@code require = 0}, as {@link CannonLoadMixin}.
 */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity")
abstract class CannonHandLoadMixin {
    /** What the hand held as the click came in: a loaded round is gone from the hand by the time the click returns. */
    @Unique
    private Item exile$loading;

    @Inject(method = "handlePlayerInteraction(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/InteractionHand;)Z",
            at = @At("HEAD"), require = 0)
    private void exile$beforeClick(Player player, BlockPos pos, Direction side, InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        ItemStack held = player.getItemInHand(hand);
        exile$loading = held.isEmpty() || !"createbigcannons".equals(BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace())
                ? null : held.getItem();
    }

    @Inject(method = "handlePlayerInteraction(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/InteractionHand;)Z",
            at = @At("RETURN"), require = 0)
    private void exile$handLoaded(Player player, BlockPos pos, Direction side, InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        Item loading = exile$loading;
        exile$loading = null;
        if (loading != null && cir.getReturnValueZ() && !player.level().isClientSide()) SkillActs.loadedCannon(player, new ItemStack(loading));
    }
}
