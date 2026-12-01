package net.saksolm.monsterexpansion.screen.util;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1.20.1's InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, scale, lookX, lookY, entity): the entity drawn at
 * a point, turned toward a look offset. 1.21's version takes a scissored box instead, so the old form is kept here.
 */
public final class InventoryEntityRender {
   private InventoryEntityRender() {
   }

   public static void renderFollowsMouse(GuiGraphics g, int x, int y, int scale, float lookX, float lookY, LivingEntity entity) {
      float yaw = (float)Math.atan((double)(lookX / 40.0F));
      float pitch = (float)Math.atan((double)(lookY / 40.0F));
      Quaternionf pose = new Quaternionf().rotateZ((float)Math.PI);
      Quaternionf cameraOrientation = new Quaternionf().rotateX(pitch * 20.0F * (float)(Math.PI / 180.0));
      pose.mul(cameraOrientation);
      float bodyRot = entity.yBodyRot;
      float yRot = entity.getYRot();
      float xRot = entity.getXRot();
      float headRotO = entity.yHeadRotO;
      float headRot = entity.yHeadRot;
      entity.yBodyRot = 180.0F + yaw * 20.0F;
      entity.setYRot(180.0F + yaw * 40.0F);
      entity.setXRot(-pitch * 20.0F);
      entity.yHeadRot = entity.getYRot();
      entity.yHeadRotO = entity.getYRot();
      InventoryScreen.renderEntityInInventory(g, (float)x, (float)y, (float)scale, new Vector3f(), pose, cameraOrientation, entity);
      entity.yBodyRot = bodyRot;
      entity.setYRot(yRot);
      entity.setXRot(xRot);
      entity.yHeadRotO = headRotO;
      entity.yHeadRot = headRot;
   }
}
