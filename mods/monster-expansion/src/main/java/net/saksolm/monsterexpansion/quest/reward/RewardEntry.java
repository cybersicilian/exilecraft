package net.saksolm.monsterexpansion.quest.reward;

import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public record RewardEntry(Supplier<? extends Item> item, int minCount, int maxCount, float chance) {
   public RewardEntry(Supplier<? extends Item> item, int minCount, int maxCount, float chance) {
      if (minCount < 1) {
         throw new IllegalArgumentException("minCount must be >= 1");
      } else if (maxCount < minCount) {
         throw new IllegalArgumentException("maxCount must be >= minCount");
      } else if (!(chance <= 0.0F) && !(chance > 1.0F)) {
         this.item = item;
         this.minCount = minCount;
         this.maxCount = maxCount;
         this.chance = chance;
      } else {
         throw new IllegalArgumentException("chance must be in (0, 1]");
      }
   }

   public ItemStack roll(RandomSource rng) {
      if (rng.nextFloat() >= this.chance) {
         return ItemStack.EMPTY;
      } else {
         int count = this.maxCount == this.minCount ? this.minCount : this.minCount + rng.nextInt(this.maxCount - this.minCount + 1);
         return new ItemStack((ItemLike)this.item.get(), count);
      }
   }
}
