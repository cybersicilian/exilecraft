package com.cybersicilian.exile_core.skills.superskill;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Industrialist's perks (#2421); Lockout is {@link Lockout} and Grinding Gears {@link GrindingGears}, both started or
 * reached from here. Spoil Heap: stone, cobble, gravel and dirt you dig drop in a heap at your feet and stay out of
 * your pack; crouch over the heap to gather it after all. Anyone else picks it up as usual. Runs after Straight in the
 * Bin ({@link WorkPerks}), so a bin underfoot still takes the spoil first.
 */
public final class IndustrialistPerks {
    public static final String SPOIL_HEAP = "industrialist.spoil_heap";
    /** On a spoil drop: this prefix and the digger's UUID. */
    static final String SPOIL_TAG = "exile_spoil:";

    private IndustrialistPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, IndustrialistPerks::onDug);
        NeoForge.EVENT_BUS.addListener(IndustrialistPerks::onPickup);
        Lockout.init();   // Grinding Gears needs no listener: KineticStressMixin calls GrindingGears
    }

    static boolean spoil(ItemStack s) {
        return s.is(Tags.Items.STONES) || s.is(Tags.Items.COBBLESTONES) || s.is(Tags.Items.GRAVELS) || s.is(ItemTags.DIRT);
    }

    private static void onDug(BlockDropsEvent e) {
        Entity digger = e.getBreaker();
        if (digger == null || e.getDrops().isEmpty() || !SuperPerks.has(digger, SPOIL_HEAP)) return;
        String tag = SPOIL_TAG + digger.getStringUUID();
        for (ItemEntity drop : e.getDrops()) {
            if (!spoil(drop.getItem())) continue;
            drop.setPos(digger.getX(), digger.getY() + 0.1, digger.getZ());
            drop.setDeltaMovement(Vec3.ZERO);
            drop.addTag(tag);
        }
    }

    /** The digger's own spoil stays on the heap unless they crouch to gather it. */
    private static void onPickup(ItemEntityPickupEvent.Pre e) {
        Player p = e.getPlayer();
        if (!p.isCrouching() && e.getItemEntity().getTags().contains(SPOIL_TAG + p.getStringUUID())) e.setCanPickup(TriState.FALSE);
    }
}
