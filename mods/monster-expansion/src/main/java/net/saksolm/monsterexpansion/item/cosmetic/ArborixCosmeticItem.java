package net.saksolm.monsterexpansion.item.cosmetic;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.item.IArborixCosmetic;
import org.jetbrains.annotations.Nullable;

public abstract class ArborixCosmeticItem extends Item implements IArborixCosmetic {
   private final IArborixCosmetic.CosmeticSlot slot;

   public ArborixCosmeticItem(Properties pProperties, IArborixCosmetic.CosmeticSlot slot) {
      super(pProperties);
      this.slot = slot;
   }

   @Override
   public IArborixCosmetic.CosmeticSlot getCosmeticSlot() {
      return this.slot;
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.arborix_cosmetic_slot." + this.slot.name().toLowerCase(Locale.ROOT))
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(10265519)))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }
}
