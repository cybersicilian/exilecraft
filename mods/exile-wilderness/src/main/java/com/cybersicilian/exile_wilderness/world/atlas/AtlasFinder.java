package com.cybersicilian.exile_wilderness.world.atlas;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/** The atlas a player carries: the one in its Curios slot if Curios is here, else the first in the inventory. */
public final class AtlasFinder {
    private static final boolean CURIOS = ModList.get() != null && ModList.get().isLoaded("curios");

    /** The client's last answer, kept for the rest of its tick (#2261): the minimap asks every frame. */
    private static Player cachedFor;
    private static int cachedTick = -1;
    private static ItemStack cached = ItemStack.EMPTY;

    static {
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (!e.getLevel().isClientSide() || cachedFor == null || cachedFor.level() != e.getLevel()) return;
            cachedFor = null;
            cached = ItemStack.EMPTY;
            cachedTick = -1;
        });
    }

    private AtlasFinder() {
    }

    /** As {@link #find}, but on the client answered once per player tick; for per-frame callers (HUD). */
    public static ItemStack findThisTick(Player player) {
        if (!player.level().isClientSide()) return find(player);
        if (player != cachedFor || player.tickCount != cachedTick) {
            cachedFor = player;
            cachedTick = player.tickCount;
            cached = find(player);
        }
        return cached;
    }

    public static ItemStack find(Player player) {
        if (CURIOS) {
            ItemStack slotted = AtlasCurios.find(player);
            if (!slotted.isEmpty()) {
                return slotted;
            }
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof AtlasItem) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }
}
