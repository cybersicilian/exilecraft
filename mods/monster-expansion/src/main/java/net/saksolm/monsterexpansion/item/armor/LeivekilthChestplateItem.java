package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.core.Holder;
import net.saksolm.monsterexpansion.item.ClientExtensionsProvider;
import net.minecraft.world.item.Item;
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
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.event.ModEventBusEventsClient;
import org.jetbrains.annotations.Nullable;

public class LeivekilthChestplateItem extends MonsterArmorItem implements ClientExtensionsProvider {
   private static final ResourceLocation ARMOR_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/models/armor/leivekilth_armor.png");

   public LeivekilthChestplateItem(Holder<ArmorMaterial> pMaterial, Type pType, Properties pProperties) {
      super(pMaterial, pType, pProperties, 16);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(ModEventBusEventsClient.getArmorRenderProperties());
   }

   @Nullable
   public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
      return ARMOR_TEXTURE;
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.leivekilth_armor.description").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(3881787)))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.leivekilth_armor.set_bonus")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(6796472)).withBold(true))
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.leivekilth_armor.frostwalker").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(3233111)))
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.leivekilth_armor.ice_armor").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(3233111)))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }
}
