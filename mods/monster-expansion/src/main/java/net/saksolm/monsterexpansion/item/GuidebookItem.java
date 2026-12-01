package net.saksolm.monsterexpansion.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.saksolm.monsterexpansion.util.DistExecutor;
import net.saksolm.monsterexpansion.util.ClientAccess;

public class GuidebookItem extends Item {
   public GuidebookItem(Properties pProperties) {
      super(pProperties);
   }

   public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pUsedHand) {
      if (pLevel.isClientSide()) {
         DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientAccess::openGuidebook);
      }

      return InteractionResultHolder.success(pPlayer.getItemInHand(pUsedHand));
   }
}
