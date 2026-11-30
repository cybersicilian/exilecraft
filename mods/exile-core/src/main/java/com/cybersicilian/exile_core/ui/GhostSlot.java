package com.cybersicilian.exile_core.ui;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * The pack-wide ghost-icon rule (Ian, 29 Nov 2026): a slot that only takes certain items shows, while empty, a faint
 * picture of what goes there. A slot of ours implements this and lists what to show; several cycle once a second.
 * Slots we do not own (vanilla's) get theirs from rules registered with {@code GhostIcons.register} on the client.
 * A slot that already has its own empty-slot icon ({@code Slot.getNoItemIcon}) keeps that instead.
 */
public interface GhostSlot {
    /** What goes in this slot, to draw faintly while it is empty; empty for nothing. */
    List<ItemStack> ghostItems();
}
