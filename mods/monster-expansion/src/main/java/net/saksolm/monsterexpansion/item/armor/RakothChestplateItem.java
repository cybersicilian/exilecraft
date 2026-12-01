package net.saksolm.monsterexpansion.item.armor;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.event.ModEventBusEventsClient;
import org.jetbrains.annotations.Nullable;

public class RakothChestplateItem extends MonsterArmorItem {
   private static final ResourceLocation ARMOR_TEXTURE = new ResourceLocation("monsterexpansion", "textures/models/armor/rakoth_armor.png");

   public RakothChestplateItem(ArmorMaterial pMaterial, Type pType, Properties pProperties) {
      super(pMaterial, pType, pProperties, 13);
   }

   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(ModEventBusEventsClient.getArmorRenderProperties());
   }

   @Nullable
   public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
      return ARMOR_TEXTURE.toString();
   }

   public void appendHoverText(ItemStack pStack, @Nullable Level pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rakoth_armor.description").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(3881787)))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rakoth_armor.set_bonus")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(13935475)).withBold(true))
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rakoth_armor.step_over_blocks").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(7889745)))
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rakoth_armor.momentum_deflect").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(7889745)))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }
}
