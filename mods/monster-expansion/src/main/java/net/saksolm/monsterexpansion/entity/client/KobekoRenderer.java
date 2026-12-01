package net.saksolm.monsterexpansion.entity.client;

import com.google.common.collect.Maps;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.entity.variant.KobekoVariant;

public class KobekoRenderer extends MobRenderer<KobekoEntity, KobekoModel<KobekoEntity>> {
   private static final Map<KobekoVariant, ResourceLocation> LOCATION_BY_VARIANT = (Map<KobekoVariant, ResourceLocation>)Util.make(
      Maps.newEnumMap(KobekoVariant.class), map -> {
         map.put(KobekoVariant.BLUE, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_blue.png"));
         map.put(KobekoVariant.LIME, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_lime.png"));
         map.put(KobekoVariant.STRAWBERRY, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_strawberry.png"));
         map.put(KobekoVariant.PALE, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_pale.png"));
         map.put(KobekoVariant.LEMON, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_lemon.png"));
         map.put(KobekoVariant.DESERT, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_desert.png"));
         map.put(KobekoVariant.NIGHT, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_night.png"));
         map.put(KobekoVariant.STRAY, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_stray.png"));
         map.put(KobekoVariant.OCEAN, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_ocean.png"));
         map.put(KobekoVariant.LEAF, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/kobeko_leaf.png"));
      }
   );
   private static final ResourceLocation GIH_NAMETAG = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/gih_kobeko.png");

   public KobekoRenderer(Context pContext) {
      super(pContext, new KobekoModel(pContext.bakeLayer(KobekoModel.LAYER_LOCATION)), 0.25F);
      this.addLayer(new KobekoArmorLayer(this, pContext));
      this.addLayer(new KobekoWeaponLayer(this, pContext.getItemInHandRenderer()));
   }

   public ResourceLocation getTextureLocation(KobekoEntity kobekoEntity) {
      if (kobekoEntity.hasCustomName()) {
         String name = kobekoEntity.getCustomName().getString();
         if ("gih".equalsIgnoreCase(name)) {
            return GIH_NAMETAG;
         }
      }

      return LOCATION_BY_VARIANT.get(kobekoEntity.getVariant());
   }
}
