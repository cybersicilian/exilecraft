package com.cybersicilian.exile_core.storage.pouch;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;

/**
 * The parts pouch (Ian, 2026-12-06): one pouch for small things, screws, gemstones, nuggets, up to
 * {@link PouchContents#CAPACITY} of them in any mix. It is vanilla's bundle with a different rule for what fits:
 * right-click a stack onto it (or it onto a stack) to put the stack in, right-click an empty slot to take the newest
 * kind out, use it in hand to tip everything out. The tooltip grid, the drop when destroyed and the saved form are
 * the bundle's own. A pouch in a chest or crate is part of nearby storage ({@link PouchHandler}), so crafting draws
 * the screws straight out of it. Vanilla's bundle stays hidden (progression/vanilla.json).
 */
public final class PartsPouchItem extends BundleItem {
    private static final int BAR_COLOR = Mth.color(0.55f, 0.42f, 0.28f);   // leather brown, not the bundle's blue

    public PartsPouchItem(Properties properties) {
        super(properties.stacksTo(1).component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY));
    }

    /** 0 empty to 1 full, for the {@code filled} model property. */
    public static float fullness(ItemStack stack) {
        return PouchContents.total(PouchContents.of(stack)) / (float) PouchContents.CAPACITY;
    }

    /** The pouch held on the cursor, right-clicked on a slot: fill from the slot's stack, or empty one kind into it. */
    @Override
    public boolean overrideStackedOnOther(ItemStack pouch, Slot slot, ClickAction action, Player player) {
        if (pouch.getCount() != 1 || action != ClickAction.SECONDARY) return false;
        BundleContents c = PouchContents.of(pouch);
        ItemStack there = slot.getItem();
        if (there.isEmpty()) {
            ItemStack out = PouchContents.first(c);
            if (out != null) {
                ItemStack left = slot.safeInsert(out.copy());
                c = PouchContents.remove(c, out, out.getCount() - left.getCount());
                removeSound(player);
            }
        } else {
            int n = PouchContents.fits(c, there);
            if (n > 0) {
                ItemStack taken = slot.safeTake(there.getCount(), n, player);
                c = PouchContents.add(c, taken, taken.getCount());
                if (!taken.isEmpty()) insertSound(player);
            }
        }
        pouch.set(DataComponents.BUNDLE_CONTENTS, c);
        return true;
    }

    /** A stack on the cursor right-clicked onto the pouch: put it in; an empty cursor takes the newest kind out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack other, Slot slot, ClickAction action, Player player,
            SlotAccess access) {
        if (pouch.getCount() != 1 || action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        BundleContents c = PouchContents.of(pouch);
        if (other.isEmpty()) {
            ItemStack out = PouchContents.first(c);
            if (out != null) {
                c = PouchContents.remove(c, out, out.getCount());
                access.set(out);
                removeSound(player);
            }
        } else {
            int n = PouchContents.fits(c, other);
            if (n > 0) {
                c = PouchContents.add(c, other, n);
                other.shrink(n);
                insertSound(player);
            }
        }
        pouch.set(DataComponents.BUNDLE_CONTENTS, c);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !PouchContents.of(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.min(1 + Math.round(fullness(stack) * 12), 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    /** "n/512": the count, where vanilla's bundle shows weight out of 64. */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_core.parts_pouch.fullness",
                PouchContents.total(PouchContents.of(stack)), PouchContents.CAPACITY).withStyle(ChatFormatting.GRAY));
    }

    private static void insertSound(Player p) {
        p.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 0.8f + p.level().getRandom().nextFloat() * 0.4f);
    }

    private static void removeSound(Player p) {
        p.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 0.8f + p.level().getRandom().nextFloat() * 0.4f);
    }
}
