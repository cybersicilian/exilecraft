package com.cybersicilian.exile_wilderness.mixin;

import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Shearing reads the mushroom's field, not its getter; send it through the getter so a Spore Cow drops foxfire. */
@Mixin(MushroomCow.class)
abstract class SporeCowShearMixin {
    @Redirect(method = "shear", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;blockState:Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState exile_wilderness$sporeCap(MushroomCow.MushroomType type) {
        return type.getBlockState();
    }
}
