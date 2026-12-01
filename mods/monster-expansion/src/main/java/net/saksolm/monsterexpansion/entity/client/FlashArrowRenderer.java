package net.saksolm.monsterexpansion.entity.client;

import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.projectile.FlashArrowEntity;
import org.jetbrains.annotations.NotNull;

public class FlashArrowRenderer extends ArrowRenderer<FlashArrowEntity> {
   public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/flash_arrow.png");

   public FlashArrowRenderer(Context context) {
      super(context);
   }

   @NotNull
   public ResourceLocation getTextureLocation(@NotNull FlashArrowEntity entity) {
      return TEXTURE;
   }
}
