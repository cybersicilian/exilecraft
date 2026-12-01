package net.saksolm.monsterexpansion.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class MonsterMaterial extends Item {
   private final String descriptionKey;
   private final DropRarity rarity;

   public MonsterMaterial(Properties properties, String descriptionKey, DropRarity rarity) {
      super(properties);
      this.descriptionKey = descriptionKey;
      this.rarity = rarity;
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable(this.descriptionKey).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(this.rarity.getDescriptionColor())))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable(this.rarity.getTranslationKey())
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(this.rarity.getRarityColor())).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   public Component getName(ItemStack pStack) {
      if (this.rarity.hasNameColor()) {
         Component defaultName = super.getName(pStack);
         Style nameStyle = Style.EMPTY.withColor(TextColor.fromRgb(this.rarity.getNameColor())).withBold(false);
         return defaultName.copy().setStyle(nameStyle);
      } else {
         return super.getName(pStack);
      }
   }

   public DropRarity getRarity() {
      return this.rarity;
   }
}
