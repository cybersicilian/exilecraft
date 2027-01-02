package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Any wrench ({@code #c:tools/wrench}, Create's in the pack) does on CelesTech's pipes what CelesTech's own does (#944):
 * set a side's mode, or with sneak take its sorter off. CelesTech's wrench is merged into Create's and its recipe is
 * off, and its pipes test for that item's class, so without this the pipes' sides could never be set. CelesTech's
 * machines read no wrench; Create's wrench dismantles them by {@code #create:wrench_pickup}. Named by string, applied
 * only with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.bloque.TuberiaBlock", remap = false)
abstract class PipeWrenchMixin {
    @Shadow
    public static ItemInteractionResult usarLlave(Level level, BlockPos pos, Player player, BlockHitResult hit) {
        throw new AssertionError();
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void exile$anyWrench(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH)) return;
        ItemInteractionResult result = usarLlave(level, pos, player, hit);
        if (result.consumesAction()) Beats.beat(player, WorkBeat.CRANK, "mechanical");
        cir.setReturnValue(result);
    }
}
