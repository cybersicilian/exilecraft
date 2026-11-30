package com.cybersicilian.exile_core.mixin.compat.ae2;

import com.cybersicilian.exile_core.world.CleanRooms;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AE2's inscriber has no task while a precision part ({@code #exile_core:clean_room_products}, the processors) would
 * come out of a room that is not clean (#450): no task, no processing, and nearby players are shown what the room
 * lacks ({@link CleanRooms}). Named by string so Exile Core needs no AE2 on its compile path; applied only with AE2
 * loaded ({@code CompatMixinPlugin}). AE2 19.2: {@code getTask()} is the one place every step asks for the recipe.
 */
@Mixin(targets = "appeng.blockentity.misc.InscriberBlockEntity", remap = false)
abstract class InscriberCleanRoomMixin {
    @Inject(method = "getTask()Lappeng/recipes/handlers/InscriberRecipe;", at = @At("RETURN"), cancellable = true)
    private void exile$cleanRoomOnly(CallbackInfoReturnable<Object> cir) {
        if (!(cir.getReturnValue() instanceof Recipe<?> recipe)) return;
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() == null) return;
        if (!CleanRooms.allows(self.getLevel(), self.getBlockPos(), recipe.getResultItem(self.getLevel().registryAccess()))) {
            cir.setReturnValue(null);
        }
    }
}
