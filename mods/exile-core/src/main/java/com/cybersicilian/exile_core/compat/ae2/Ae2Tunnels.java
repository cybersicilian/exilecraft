package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * No FE or fluid P2P attunement (#953, storage family item 8; ledger {@code recipe:ae2:p2p_attunements}): power moves
 * on Oritech cables and fluids in Create pipes, so a bucket, a tank or a battery no longer turns an ME P2P tunnel into
 * a fluid or energy one. The attunement tags are emptied by data; AE2 also attunes by capability (any item with a
 * fluid or energy handler), so {@code P2PAttunementMixin} asks here after AE2's lookup, whichever path found the
 * tunnel. The tunnels refused are a tag, so the pack can move it. Only loaded when AE2 is.
 */
public final class Ae2Tunnels {
    public static final TagKey<Item> UNATTUNABLE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "storage/unattunable_tunnels"));

    private Ae2Tunnels() {}

    /** The tunnel an item attunes to, or empty when that tunnel is one the pack refuses. */
    public static ItemStack attuned(ItemStack tunnel) {
        return tunnel.is(UNATTUNABLE) ? ItemStack.EMPTY : tunnel;
    }
}
