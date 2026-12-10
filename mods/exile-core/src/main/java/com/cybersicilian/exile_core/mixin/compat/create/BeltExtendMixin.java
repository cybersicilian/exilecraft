package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.BeltSlicer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Belt bodies (#2617 item 4): lengthening a belt with a belt connector places a fresh segment, which Create makes as a
 * new block entity, so it came back kelp. Once Create has rebuilt the belt, every segment takes the body of the
 * segment that was clicked, which keeps its block entity. Cutting a belt keeps each half's segments, and their bodies,
 * as they were. Applied only with Create loaded.
 */
@Mixin(value = BeltSlicer.class, remap = false)
abstract class BeltExtendMixin {
    @Inject(method = "useConnector", at = @At("RETURN"))
    private static void exile$keepBody(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                       BlockHitResult hit, BeltSlicer.Feedback feedback, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (level.isClientSide || !cir.getReturnValue().consumesAction()) return;
        BeltBlockEntity clicked = BeltHelper.getSegmentBE(level, pos);
        if (clicked != null) BeltBodies.fit(clicked, BeltBodies.of(clicked));
    }
}
