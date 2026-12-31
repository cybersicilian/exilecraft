package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.FreightMath;
import com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.box.PackageItem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Work on the actual nine-slot Create parcel. Its cargo is a distinct data component. */
public final class Freight {
    private static final String PADDED = "exile_fragile";

    private Freight() {}

    public static boolean parcel(ItemStack item) { return PackageItem.isPackage(item); }
    public static String address(ItemStack item) { return PackageItem.getAddress(item); }

    public static List<ItemStack> contents(ItemStack item) {
        return item.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY)
                .stream().filter(s -> !s.isEmpty()).toList();
    }

    public static boolean sealed(ItemStack item) {
        return parcel(item) && OddJobsWaveEightPerks.isSealedPackage(item);
    }

    static boolean addressedTo(ItemStack item, UUID recipient) {
        return recipient != null && recipient.toString().equals(item
                .getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .getString(OddJobsWaveEightPerks.SEALED_FOR_KEY));
    }

    public static boolean mayOpen(ItemStack item, ServerPlayer player) {
        return !sealed(item) || player != null && !(player instanceof FakePlayer)
                && addressedTo(item, Characters.id(player));
    }

    public static boolean padded(ItemStack item) {
        return parcel(item) && item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PADDED);
    }

    public static boolean guarded(ItemStack item) { return sealed(item) || padded(item); }

    public static boolean canPad(ItemStack item) {
        return item.getCount() == 1 && parcel(item) && !padded(item) && !contents(item).isEmpty();
    }

    public static boolean pad(ItemStack item) {
        if (!canPad(item)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putString(PADDED, "1"));
        item.set(DataComponents.MAX_STACK_SIZE, 1);
        return true;
    }

    /** A fragment or a crafting job belongs to Create's order and must stay in it. */
    static boolean plain(ItemStack item) {
        return item.getCount() == 1 && parcel(item) && !sealed(item)
                && !PackageItem.hasOrderData(item) && PackageItem.getOrderContext(item) == null;
    }

    public static boolean canSeal(ItemStack item) {
        return plain(item) && !contents(item).isEmpty();
    }

    public static boolean seal(ItemStack item, UUID character) {
        if (character == null || !canSeal(item)) return false;
        OddJobsWaveEightPerks.sealPackage(item, character.toString());
        return true;
    }

    /** Compare routing and every non-cargo component before consuming the second wrapper. */
    public static ItemStack merge(ItemStack first, ItemStack second) {
        if (first == second || !plain(first) || !plain(second) || address(first).isBlank()
                || !address(first).equals(address(second))) return ItemStack.EMPTY;
        var a = contents(first);
        var b = contents(second);
        if (a.isEmpty() || b.isEmpty() || a.size() > PackageItem.SLOTS || b.size() > PackageItem.SLOTS)
            return ItemStack.EMPTY;
        var joined = first.copy();
        var other = second.copy();
        joined.remove(AllDataComponents.PACKAGE_CONTENTS);
        other.remove(AllDataComponents.PACKAGE_CONTENTS);
        if (!joined.getComponentsPatch().equals(other.getComponentsPatch())) return ItemStack.EMPTY;
        var all = new ArrayList<>(a);
        all.addAll(b);
        var totals = FreightMath.totals(all, ItemStack::isSameItemSameComponents, ItemStack::getCount);
        var plan = FreightMath.pack(totals, ItemStack::getMaxStackSize, PackageItem.SLOTS);
        if (plan.isEmpty()) return ItemStack.EMPTY;
        var cargo = plan.stream().map(lot -> lot.sample().copyWithCount(lot.count())).toList();
        joined.set(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.fromItems(cargo));
        return joined;
    }
}
