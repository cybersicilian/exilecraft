package net.saksolm.monsterexpansion.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeMod;

public class SpearItem extends TieredItem {
   private final float attackDamage;
   private final float attackSpeedModifier;
   private final float attackRangeModifier;
   protected static final UUID BASE_ATTACK_RANGE_UUID = UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785BCB3");

   public SpearItem(Tier pTier, int pAttackDamageModifier, float pAttackSpeedModifier, float pAttackRangeModifier, Properties pProperties) {
      super(pTier, pProperties);
      this.attackDamage = (float)pAttackDamageModifier + pTier.getAttackDamageBonus();
      this.attackSpeedModifier = pAttackSpeedModifier;
      this.attackRangeModifier = pAttackRangeModifier;
   }

   public boolean hurtEnemy(ItemStack pStack, LivingEntity pTarget, LivingEntity pAttacker) {
      pStack.hurtAndBreak(1, pAttacker, player -> player.broadcastBreakEvent(EquipmentSlot.MAINHAND));
      return true;
   }

   public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
      Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
      builder.putAll(super.getAttributeModifiers(slot, stack));
      if (slot == EquipmentSlot.MAINHAND) {
         builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", (double)this.attackDamage, Operation.ADDITION));
         builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", (double)this.attackSpeedModifier, Operation.ADDITION));
         builder.put(
            (Attribute)ForgeMod.ENTITY_REACH.get(),
            new AttributeModifier(BASE_ATTACK_RANGE_UUID, "Weapon modifier", (double)this.attackRangeModifier, Operation.ADDITION)
         );
      }

      return builder.build();
   }

   public boolean canAttackBlock(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer) {
      return !pPlayer.isCreative();
   }

   public int getEnchantmentValue() {
      return this.getTier().getEnchantmentValue();
   }

   public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
      return enchantment.category == EnchantmentCategory.WEAPON ? true : super.canApplyAtEnchantingTable(stack, enchantment);
   }
}
