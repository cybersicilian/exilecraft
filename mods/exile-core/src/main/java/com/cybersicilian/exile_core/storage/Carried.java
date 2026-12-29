package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.inventory.BackSlot;
import com.cybersicilian.exile_core.inventory.KindSlots;
import com.cybersicilian.exile_core.inventory.PackRows;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The goods someone has with them (#1940): their own rows, back and dedicated cargo slots, one level into containers (a
 * backpack or anything else with an item handler, a shulker-like box, a bundle), and the storage that travels with
 * them ({@link PackAnimals#hauled}: what they ride, lead or draw, and a contraption they ride), also one level into
 * the containers inside it. Read-only: the stacks returned are for counting, never for changing.
 */
public final class Carried {
    private Carried() {}

    /** Every stack {@code p} has with them, each container's contents listed after it. */
    public static List<ItemStack> goods(Player p) {
        List<ItemStack> out = pack(p);
        for (PackAnimals.MobileStorage hauled : PackAnimals.hauled(p)) {
            IItemHandler h = hauled.handler();
            for (int i = 0; i < h.getSlots(); i++) add(h.getStackInSlot(i), out, !p.level().isClientSide);
        }
        return out;
    }

    /** Personal goods. Only the server can read the authoritative storage behind a backpack UUID. */
    public static List<ItemStack> pack(Player p) {
        List<ItemStack> out = new ArrayList<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) add(inv.getItem(i), out, !p.level().isClientSide);
        // These aren't vanilla inventory indices. Read each physical store once, never its menu mirrors.
        if (!p.level().isClientSide) {
            ItemStack back = BackSlot.get(p);
            IItemHandler pack = PackRows.open(back);
            if (pack != null) {
                out.add(back);
                cargo(pack, out);
            }
            for (List<ItemStack> slots : KindSlots.open(p).values()) {
                for (ItemStack stack : slots) add(stack, out, true);
            }
            for (Ammo.Kind kind : Ammo.Kind.values()) {
                for (ItemStack stack : AmmoSlots.stacks(p, kind)) add(stack, out, true);
            }
        }
        return out;
    }

    private static void add(ItemStack s, List<ItemStack> out, boolean server) {
        if (s.isEmpty()) return;
        append(s, out);
        if (HolderItem.is(s) || PackedContents.parcel(s) != null) return;
        // A pack's automation view may filter the contents. The raw handler is authoritative.
        IItemHandler pack = server ? PackRows.open(s) : null;
        if (pack != null) cargo(pack, out);
        else for (ItemStack in : inside(s)) append(in, out);
    }

    private static void cargo(IItemHandler pack, List<ItemStack> out) {
        for (int i = 0; i < pack.getSlots(); i++) append(pack.getStackInSlot(i), out);
    }

    /** Folded lines are stacks represented by a one-item sample and a separate quantity. */
    private static void append(ItemStack s, List<ItemStack> out) {
        if (s.isEmpty()) return;
        out.add(s);
        // A sealed parcel may also be inside a pack. Its contents are the goods, even without an item handler.
        ItemContainerContents parcel = PackedContents.parcel(s);
        if (parcel != null) {
            for (ItemStack item : parcel.nonEmptyItemsCopy()) append(item, out);
        } else if (HolderItem.is(s)) {
            for (HolderLines.Line line : HolderItem.lines(s).lines()) out.add(line.item().copyWithCount(line.count()));
        }
    }

    /** What an item holds, one level deep: its item handler, else its container or bundle contents; none for the rest. */
    public static List<ItemStack> inside(ItemStack s) {
        ItemContainerContents parcel = PackedContents.parcel(s);
        if (parcel != null) {
            List<ItemStack> goods = new ArrayList<>();
            parcel.nonEmptyItemsCopy().forEach(goods::add);
            return goods;
        }
        IItemHandler h = s.getCapability(Capabilities.ItemHandler.ITEM);
        List<ItemStack> out = new ArrayList<>();
        if (h != null) {
            for (int i = 0; i < h.getSlots(); i++) out.add(h.getStackInSlot(i));
            return out;
        }
        ItemContainerContents box = s.get(DataComponents.CONTAINER);
        if (box != null) box.nonEmptyItemsCopy().forEach(out::add);
        BundleContents bundle = s.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) bundle.items().forEach(out::add);
        return out;
    }
}
