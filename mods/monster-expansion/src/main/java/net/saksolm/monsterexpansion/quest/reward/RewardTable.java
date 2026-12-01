package net.saksolm.monsterexpansion.quest.reward;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class RewardTable {
   private final List<RewardEntry> entries;

   private RewardTable(List<RewardEntry> entries) {
      this.entries = List.copyOf(entries);
   }

   public List<ItemStack> roll(RandomSource rng) {
      List<ItemStack> results = new ArrayList<>();

      for (RewardEntry entry : this.entries) {
         ItemStack stack = entry.roll(rng);
         if (!stack.isEmpty()) {
            results.add(stack);
         }
      }

      return results;
   }

   public List<RewardEntry> getEntries() {
      return this.entries;
   }

   public static RewardTable.Builder builder() {
      return new RewardTable.Builder();
   }

   public static final class Builder {
      private final List<RewardEntry> entries = new ArrayList<>();

      public RewardTable.Builder add(Supplier<? extends Item> item, int minCount, int maxCount, float chance) {
         this.entries.add(new RewardEntry(item, minCount, maxCount, chance));
         return this;
      }

      public RewardTable.Builder add(Supplier<? extends Item> item, int count, float chance) {
         return this.add(item, count, count, chance);
      }

      public RewardTable.Builder add(Supplier<? extends Item> item, int minCount, int maxCount) {
         return this.add(item, minCount, maxCount, 1.0F);
      }

      public RewardTable.Builder add(Supplier<? extends Item> item, int count) {
         return this.add(item, count, count, 1.0F);
      }

      public RewardTable build() {
         if (this.entries.isEmpty()) {
            throw new IllegalStateException("RewardTable must have at least one entry");
         } else {
            return new RewardTable(this.entries);
         }
      }
   }
}
