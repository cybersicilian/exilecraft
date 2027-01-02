package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.alchemy.AlchemyXp;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.campfire.DryingRackTakes;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The apothecary (#1184, docs/workshops.md): Alchemy's room. Its hub is the Alchemy bench (Ian, 2026-12-03, by card;
 * {@link ApothecaryBench}); the room is what touches the bench, or touches a block that does, or stands in the same room, by the workshop tags
 * {@code exile_core:workshop/apothecary/*}: cauldrons, drying racks ({@value #RACK}) and storage, the reagent shelves.
 * The cauldron is worked by hand as before. The room only helps, and only with the bench in it: a card or remembered
 * brew repeated at a cauldron of the room takes what the pack lacks off the shelves, and herbs dried on a rack in the
 * room pay Alchemy XP when taken. Nothing in it is required.
 */
public final class Apothecary {
    public static final String DOMAIN = "apothecary";
    public static final String CAULDRON = "cauldron", RACK = "rack", BENCH = "bench";
    /** What a rack in the room pays Alchemy XP for when it is taken dry. */
    public static final TagKey<Item> DRIED =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/apothecary/dried"));

    private Apothecary() {}

    /** The room around {@code at}, a cauldron or any block of the room (the block at {@code at} itself is not listed). */
    public static Workshop.Layout room(Level level, BlockPos at) {
        return WorkshopScanner.room(level, at, DOMAIN);
    }

    /** The reagent shelves a cauldron reaches: every storage block of its room, when the room has its bench. */
    public static List<IItemHandler> shelves(Level level, BlockPos cauldron) {
        Workshop.Layout room = room(level, cauldron);
        return room.has(BENCH) ? shelvesOf(level, room) : List.of();
    }

    /** Every storage block of {@code room}. */
    public static List<IItemHandler> shelvesOf(Level level, Workshop.Layout room) {
        return WorkshopScanner.sources(level, room, null, null);
    }

    /** Whether the pack and the shelves together hold everything a repeat takes (in creative, always). */
    public static boolean carries(ServerPlayer p, AlchemyPlayers.Needs needs, List<IItemHandler> shelves) {
        return new BrewStock(p, needs, shelves).ready();
    }

    /** Keep the public helper for existing callers. A refusal leaves the bill unpaid. */
    public static void take(ServerPlayer p, AlchemyPlayers.Needs needs, List<IItemHandler> shelves) {
        new BrewStock(p, needs, shelves).pay(p);
    }

    /** Matching items on the shelves, each stack once: both halves of a double chest hand out the same stacks. */
    static int count(List<IItemHandler> shelves, List<String> keys) {
        Set<ItemStack> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        int n = 0;
        for (IItemHandler h : shelves) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (seen.add(s) && AlchemyTables.matchesAny(s, keys)) n += s.getCount();
            }
        }
        return n;
    }

    /**
     * A rack at {@code rack} handed {@code stack} to {@code p}: herbs it dried itself, in a room with the Alchemy bench,
     * pay Alchemy XP, as much as a finish at the bench. Hanging dried herbs up again pays nothing.
     */
    public static boolean rackTaken(ServerPlayer p, Level level, BlockPos rack, ItemStack stack) {
        if (!stack.is(DRIED) || !DryingRackTakes.fresh(stack) || !room(level, rack).has(BENCH)) return false;
        ExileXp.award(p, Skill.ALCHEMY, AlchemyXp.finish(AlchemyEffects.CFG) * stack.getCount());
        return true;
    }
}
