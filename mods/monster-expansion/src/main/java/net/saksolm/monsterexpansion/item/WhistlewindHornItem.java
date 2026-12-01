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

public class WhistlewindHornItem extends Item {
   public WhistlewindHornItem(Properties pProperties) {
      super(pProperties);
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.whistlewind_horn.description").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(3881787)))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.kobeko_gadget").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(7883349)).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }
}
