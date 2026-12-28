package com.cybersicilian.exile_core.mixin.compat.macaw;

import com.cybersicilian.exile_core.client.perf.ChairRotations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "com.mcwfurnitures.kikoz.objects.chairs.ModernChair",
        "com.mcwfurnitures.kikoz.objects.chairs.ClassicChair",
        "com.mcwfurnitures.kikoz.objects.chairs.StripedChair"
}, remap = false)
abstract class ChairRotationsMixin {
    @Shadow(remap = false) @Final private static VoxelShape SHAPE;

    @WrapOperation(method = "runCalculation", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/mcwfurnitures/kikoz/MacawsFurnitures;"
                    + "calculateShapes(Lnet/minecraft/core/Direction;Lnet/minecraft/world/phys/shapes/VoxelShape;)"
                    + "Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape exile$chairRotation(Direction direction, VoxelShape source, Operation<VoxelShape> original) {
        return ChairRotations.rotate(this, SHAPE, direction, source, original);
    }
}
