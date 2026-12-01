package net.saksolm.monsterexpansion.mixin;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Camera.class})
public class ArborixCameraMixin {
   @Shadow
   private Entity entity;
   @Shadow
   private BlockGetter level;
   @Shadow
   private Vec3 position;
   @Shadow
   @Final
   private Vector3f forwards;

   @ModifyArg(
      method = {"setup"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"
      ),
      index = 0
   )
   private float increaseMountCameraDistance(float defaultDistance) {
      return this.entity != null && this.entity.getVehicle() instanceof ArborixEntity ? 8.0F : defaultDistance;
   }

   @Inject(
      method = {"getMaxZoom(F)F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void customMountZoom(float startingDistance, CallbackInfoReturnable<Float> cir) {
      if (this.entity != null && this.entity.getVehicle() instanceof ArborixEntity) {
         double thresholdY = this.entity.getY() + 1.0;
         Vec3 targetPos = new Vec3(
            this.position.x - (double)this.forwards.x() * startingDistance,
            this.position.y - (double)this.forwards.y() * startingDistance,
            this.position.z - (double)this.forwards.z() * startingDistance
         );
         HitResult hitResult = (HitResult)BlockGetter.traverseBlocks(this.position, targetPos, this.position, (context, pos) -> {
            if ((double)pos.getY() >= thresholdY) {
               return null;
            } else {
               BlockState state = this.level.getBlockState(pos);
               VoxelShape shape = state.getVisualShape(this.level, pos, CollisionContext.of(this.entity));
               return shape.isEmpty() ? null : shape.clip(this.position, targetPos, pos);
            }
         }, context -> BlockHitResult.miss(targetPos, Direction.UP, BlockPos.containing(targetPos)));
         if (hitResult != null && hitResult.getType() != Type.MISS) {
            double groundDistance = hitResult.getLocation().distanceTo(this.position);
            cir.setReturnValue((float)Math.max(0.0, groundDistance - 0.1));
            return;
         }

         cir.setReturnValue(startingDistance);
      }
   }
}
