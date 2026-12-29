package com.cybersicilian.exile_legends.emporium;

import com.mojang.math.Transformation;
import java.util.HashMap;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ChunkPos;
import org.joml.Vector3f;

/** Vanilla non-interactive display entities. Never storage, dropped stacks or a second way to buy. */
final class EmporiumDisplays {
    private static final String SLOT = "rhev_showcase";
    private EmporiumDisplays() {}

    /** Reconcile after a load, a purchase or a new visit. Sold lots leave gaps until the door moves. */
    static void sync(ServerLevel level, MerchantOffers offers, List<ItemStack> gallery) {
        for (int x = -1; x <= 0; x++) for (int z = -1; z <= 0; z++)
            if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return;
        var old = new HashMap<Integer, ItemDisplay>();
        for (ItemDisplay display : level.getEntitiesOfClass(ItemDisplay.class, EmporiumRoom.ROOM,
                d -> d.getPersistentData().contains(SLOT))) {
            int slot = display.getPersistentData().getInt(SLOT);
            if (old.putIfAbsent(slot, display) != null) display.discard();
        }
        for (int i = 0; i < gallery.size(); i++) {
            int id = -1 - i;
            show(level, old.remove(id), id, gallery.get(i), EmporiumLayout.frame(i), 66.94, -3.50, 1.16f, 0);
        }
        for (int i = 0; i < offers.size(); i++) {
            var offer = offers.get(i);
            if (offer.isOutOfStock() || offer.getResult().isEmpty()) continue;
            int pad = i % EmporiumLayout.PADS;
            int row = i / EmporiumLayout.PADS;
            show(level, old.remove(i), i, offer.getResult(), EmporiumLayout.x(pad),
                    65.62 + 1.12 * row, EmporiumLayout.z(pad), 1.02f, EmporiumLayout.yaw(pad));
        }
        old.values().forEach(ItemDisplay::discard);
    }

    private static void show(ServerLevel level, ItemDisplay display, int slot, ItemStack item,
                             double x, double y, double z, float scale, float yaw) {
        if (display != null && display.distanceToSqr(x,y,z) > .001) {
            display.discard();
            display = null;
        }
        if (display != null) {
            if (!ItemStack.matches(display.getSlot(0).get(), item)) display.getSlot(0).set(item.copy());
            return;
        }
        var fresh = EntityType.ITEM_DISPLAY.create(level);
        if (fresh == null) return;
        fresh.moveTo(x, y, z, yaw, 0);
        CompoundTag tag = fresh.saveWithoutId(new CompoundTag());
        tag.putString("item_display", "fixed");
        tag.putBoolean("Invulnerable", true);
        Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE,
                new Transformation(null, null, new Vector3f(scale), null)).ifSuccess(t -> tag.put("transformation", t));
        fresh.load(tag);
        fresh.getSlot(0).set(item.copy());
        fresh.getPersistentData().putInt(SLOT, slot);
        level.addFreshEntity(fresh);
    }
}
