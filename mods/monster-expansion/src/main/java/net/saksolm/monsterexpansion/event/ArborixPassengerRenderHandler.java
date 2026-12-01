package net.saksolm.monsterexpansion.event;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent.Pre;
import net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.saksolm.monsterexpansion.entity.client.ArborixModel;
import net.saksolm.monsterexpansion.entity.client.ArborixRenderer;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import org.joml.Matrix4f;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE,
   value = {Dist.CLIENT}
)
public class ArborixPassengerRenderHandler {
   private static final Field cameraPositionField = ObfuscationReflectionHelper.findField(Camera.class, "position");

   @SubscribeEvent
   public static void onRenderPassenger(Pre<?, ?> event) {
      Entity entity = event.getEntity();
      if (entity.getVehicle() instanceof ArborixEntity arborix) {
         PoseStack poseStack = event.getPoseStack();
         if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(arborix) instanceof ArborixRenderer arborixRenderer) {
            ArborixModel<ArborixEntity> model = arborixRenderer.getModel();
            float partialTick = event.getPartialTick();
            float limbSwingAmount = arborix.walkAnimation.speed(partialTick);
            float limbSwing = arborix.walkAnimation.position(partialTick);
            float yBodyRot = Mth.lerp(partialTick, arborix.yBodyRotO, arborix.yBodyRot);
            float yHeadRot = Mth.lerp(partialTick, arborix.yHeadRotO, arborix.yHeadRot);
            float netHeadYaw = yHeadRot - yBodyRot;
            float headPitch = Mth.lerp(partialTick, arborix.xRotO, arborix.getXRot());
            float ageInTicks = (float)arborix.tickCount + partialTick;
            model.prepareMobModel(arborix, limbSwing, limbSwingAmount, partialTick);
            model.setupAnim(arborix, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            applyChestBoneTransform(poseStack, model, arborix);
         }
      }
   }

   @SubscribeEvent
   public static void onCameraSetup(ComputeCameraAngles event) {
      Camera camera = event.getCamera();
      if (camera.getEntity() instanceof Player player) {
         if (player.getVehicle() instanceof ArborixEntity arborix) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
               if (mc.getEntityRenderDispatcher().getRenderer(arborix) instanceof ArborixRenderer arborixRenderer) {
                  ArborixModel model = arborixRenderer.getModel();
                  float partialTick = (float)event.getPartialTick();
                  float limbSwingAmount = arborix.walkAnimation.speed(partialTick);
                  float limbSwing = arborix.walkAnimation.position(partialTick);
                  float yBodyRot = Mth.lerp(partialTick, arborix.yBodyRotO, arborix.yBodyRot);
                  float yHeadRot = Mth.lerp(partialTick, arborix.yHeadRotO, arborix.yHeadRot);
                  float netHeadYaw = yHeadRot - yBodyRot;
                  float headPitch = Mth.lerp(partialTick, arborix.xRotO, arborix.getXRot());
                  float ageInTicks = (float)arborix.tickCount + partialTick;
                  model.prepareMobModel(arborix, limbSwing, limbSwingAmount, partialTick);
                  model.setupAnim(arborix, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
                  PoseStack ps = new PoseStack();
                  float scale = 0.0625F;
                  applyBoneTransform(ps, model.root(), scale);
                  applyBoneTransform(ps, model.root().getChild("body"), scale);
                  applyBoneTransform(ps, model.root().getChild("body").getChild("torso"), scale);
                  applyBoneTransform(ps, model.getChest(), scale);
                  Matrix4f mat = ps.last().pose();
                  double dx = (double)mat.m30();
                  double dy = (double)mat.m31();
                  double dz = (double)mat.m32();
                  double yawRad = Math.toRadians((double)yBodyRot);
                  double cosYaw = Math.cos(yawRad);
                  double sinYaw = Math.sin(yawRad);
                  double worldX = dx * cosYaw - dz * sinYaw;
                  double worldZ = dx * sinYaw + dz * cosYaw;

                  try {
                     Vec3 currentPos = (Vec3)cameraPositionField.get(camera);
                     cameraPositionField.set(camera, currentPos.add(worldX, dy, worldZ));
                  } catch (IllegalAccessException var37) {
                  }
               }
            }
         }
      }
   }

   private static void applyChestBoneTransform(PoseStack poseStack, ArborixModel<?> model, ArborixEntity arborix) {
      float entityYaw = arborix.yBodyRot;
      float scale = 0.0625F;
      poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));
      applyBoneTransform(poseStack, model.root(), scale);
      applyBoneTransform(poseStack, model.root().getChild("body"), scale);
      applyBoneTransform(poseStack, model.root().getChild("body").getChild("torso"), scale);
      applyBoneTransform(poseStack, model.getChest(), scale);
      poseStack.mulPose(Axis.YP.rotationDegrees(entityYaw));
   }

   private static void applyBoneTransform(PoseStack poseStack, ModelPart bone, float scale) {
      if (bone.x != 0.0F) {
         poseStack.translate(bone.x * scale, 0.0F, 0.0F);
      }

      if (bone.y != 0.0F) {
         poseStack.translate(0.0F, bone.y * -scale, 0.0F);
      }

      if (bone.z != 0.0F) {
         poseStack.translate(0.0F, 0.0F, bone.z * -scale);
      }

      if (bone.zRot != 0.0F) {
         poseStack.mulPose(Axis.ZP.rotation(-bone.zRot));
      }

      if (bone.yRot != 0.0F) {
         poseStack.mulPose(Axis.YP.rotation(-bone.yRot));
      }

      if (bone.xRot != 0.0F) {
         poseStack.mulPose(Axis.XP.rotation(bone.xRot));
      }
   }
}
