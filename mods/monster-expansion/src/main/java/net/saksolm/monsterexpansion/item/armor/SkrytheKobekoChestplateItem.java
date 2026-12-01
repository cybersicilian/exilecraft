package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.tags.EnchantmentTags;
import net.minecraft.core.Holder;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.item.IKobekoArmor;
import org.jetbrains.annotations.Nullable;

public class SkrytheKobekoChestplateItem extends Item implements IKobekoArmor {
   public SkrytheKobekoChestplateItem(Properties pProperties) {
      super(pProperties);
   }

   @Override
   public IKobekoArmor.ArmorSlot getArmorType() {
      return IKobekoArmor.ArmorSlot.CHESTPLATE;
   }

   @Override
   public int getDefense() {
      return 9;
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.skrythe_kobeko_armor.description")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(10526880)).withItalic(true))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.skrythe_kobeko_armor.set_bonus")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(6452106)).withBold(true))
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.skrythe_kobeko_armor.fall_resistance").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(4411486)))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.kobeko_armor.armor")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(6452106)))
            .append(Component.literal(String.valueOf(this.getDefense())).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(13684944))))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
      return enchantment.is(EnchantmentTags.ARMOR_EXCLUSIVE) || enchantment.is(Enchantments.UNBREAKING) || enchantment.is(Enchantments.MENDING);
   }
}
