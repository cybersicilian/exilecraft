package com.li64.tide.util;

import com.google.common.collect.ImmutableList;
import com.li64.tide.compat.CatchGates;
import com.li64.tide.data.TideData;
import com.li64.tide.data.item.TideItemData;
import com.li64.tide.data.rods.BaitContents;
import com.li64.tide.data.rods.BaitData;
import com.li64.tide.registries.TideItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public class BaitUtils {
    /** Commit the bait before another hook can use it. Only spent bait leaves a container. */
    public static void spend(ItemStack rod, Player angler, RandomSource rng, Consumer<ItemStack> returns) {
        if (!hasBait(rod)) return;
        BaitContents.Mutable contents = new BaitContents.Mutable(TideItemData.BAIT_CONTENTS.getOrDefault(rod, new BaitContents()));
        List<ItemStack> eaten = contents.shrinkEaten(angler, rng);
        TideItemData.BAIT_CONTENTS.set(rod, contents.toImmutable());
        for (ItemStack spent : eaten) {
            ItemStack left = CatchGates.baitLeft(spent);
            if (!left.isEmpty()) returns.accept(left);
        }
    }

    public static void giveBack(Player angler, ItemStack left) {
        if (!angler.getInventory().add(left)) angler.drop(left, false);
    }

    public static boolean hasBait(ItemStack rod) {
        if (rod == null) return false;
        return !getBaitItems(rod).isEmpty();
    }

    public static boolean hasBait(Item bait, ItemStack rod) {
        if (rod == null) return false;
        return getBaitItems(rod).stream().anyMatch(s -> s.is(bait));
    }

    public static List<ItemStack> getBaitItems(ItemStack rod) {
        if (rod == null) return List.of();
        BaitContents contents = TideItemData.BAIT_CONTENTS.getOrDefault(rod, new BaitContents());
        return contents.items().stream().filter(s -> !s.isEmpty()).toList();
    }

    public static boolean isBait(ItemStack stack) {
        return getBaitData(stack).isPresent();
    }

    // Exilecraft fork (FORK.md, change 15): bait Tide's data doesn't know (a netted critter) comes from the catch gates.
    public static Optional<BaitData> getBaitData(ItemStack stack) {
        Optional<BaitData> own = TideData.BAIT.get().stream()
                .filter(baitData -> stack.is(baitData.getItem()))
                .findFirst();
        if (own.isPresent() || stack.isEmpty()) return own;
        int[] other = CatchGates.bait(stack);
        return other == null ? Optional.empty() : Optional.of(new BaitData(stack.getItem(), other[0], other[1]));
    }

    /** A gate bait that isn't lavaproof burns on a hook in lava (FORK.md, change 15); Tide's own bait never does. */
    public static boolean burnsInLava(ItemStack stack) {
        int[] other = CatchGates.bait(stack);
        return other != null && other[2] == 0;
    }

    /** The bite speed of the rod's bait that burns in lava, taken off a hook there. */
    public static int getBurntSpeed(ItemStack rod) {
        return getBaitItems(rod).stream().filter(BaitUtils::burnsInLava).mapToInt(BaitUtils::getBaitSpeed).sum();
    }

    /** The luck of the rod's bait that burns in lava, taken off a hook there. */
    public static int getBurntLuck(ItemStack rod) {
        return getBaitItems(rod).stream().filter(BaitUtils::burnsInLava).mapToInt(BaitUtils::getBaitLuck).sum();
    }

    public static int getBaitSpeed(ItemStack stack) {
        return getBaitData(stack).map(BaitData::speedBonus).orElse(0);
    }

    public static int getBaitLuck(ItemStack stack) {
        return getBaitData(stack).map(BaitData::luckBonus).orElse(0);
    }

    public static int getCrateChance(ItemStack stack) {
        return stack.is(TideItems.MAGNETIC_BAIT) ? 25 : 0;
    }

    public static int getCombinedSpeed(ItemStack rod) {
        return getBaitItems(rod).stream().mapToInt(BaitUtils::getBaitSpeed).sum();
    }

    public static int getCombinedLuck(ItemStack rod) {
        return getBaitItems(rod).stream().mapToInt(BaitUtils::getBaitLuck).sum();
    }

    public static List<Component> getDescriptionLines(ItemStack bait) {
        ArrayList<Component> builder = new ArrayList<>();
        if (!isBait(bait)) return ImmutableList.copyOf(builder);

        int speed = getBaitSpeed(bait);
        int luck = getBaitLuck(bait);
        int crateChance = getCrateChance(bait);

        if (speed != 0)
            builder.add(Component.translatable("text.tide.bait_tooltip.speed",
                    (speed < 0 ? "" : "+") + speed).withStyle(ChatFormatting.BLUE));
        if (luck != 0)
            builder.add(Component.translatable("text.tide.bait_tooltip.lucky",
                    (luck < 0 ? "" : "+") + luck).withStyle(ChatFormatting.BLUE));
        if (crateChance != 0)
            builder.add(Component.translatable("text.tide.bait_tooltip.crate",
                    (crateChance < 0 ? "" : "+") + crateChance + "%").withStyle(ChatFormatting.BLUE));

        if (!builder.isEmpty()) builder.add(0, Component.translatable("text.tide.bait_tooltip.prefix").withStyle(ChatFormatting.GRAY));
        else builder.add(0, Component.translatable("text.tide.bait_tooltip.unknown_effects").withStyle(ChatFormatting.GRAY));

        // new line should be placed before text
        builder.add(0, Component.empty());
        return ImmutableList.copyOf(builder);
    }

    public static Optional<ItemStack> getFirstBaitItem(ItemStack rod) {
        List<ItemStack> baitItems = getBaitItems(rod);
        if (baitItems.isEmpty()) return Optional.empty();
        return Optional.ofNullable(baitItems.get(0));
    }
}
