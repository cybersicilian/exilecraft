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

public class MonsterArmorSetItem extends MonsterArmorItem implements ClientExtensionsProvider {
   private final ResourceLocation armorTexture;
   private final List<MonsterArmorSetItem.TooltipEntry> tooltipEntries;

   public MonsterArmorSetItem(
      Holder<ArmorMaterial> material,
      Type type,
      Properties properties,
      int defenseValue,
      ResourceLocation armorTexture,
      List<MonsterArmorSetItem.TooltipEntry> tooltipEntries
   ) {
      super(material, type, properties, defenseValue);
      this.armorTexture = armorTexture;
      this.tooltipEntries = tooltipEntries;
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(ModEventBusEventsClient.getArmorRenderProperties());
   }

   @Nullable
   public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
      return this.armorTexture;
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      for (MonsterArmorSetItem.TooltipEntry entry : this.tooltipEntries) {
         if (entry.translationKey().isEmpty()) {
            pTooltipComponents.add(Component.literal(""));
         } else {
            Style style = Style.EMPTY.withColor(TextColor.fromRgb(entry.color()));
            if (entry.bold()) {
               style = style.withBold(true);
            }

            pTooltipComponents.add(Component.translatable(entry.translationKey()).setStyle(style));
         }
      }

      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   public static record TooltipEntry(String translationKey, int color, boolean bold) {
   }
}
