package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One thing a set of laid parts can be put together into on the bench. Plans come from {@link PlanSource}s (Tinkers'
 * own tool recipes, gun plans); the bench only ever talks to this, so any source's plans are seated by the same
 * hammer blows and graded by the same rule.
 */
public interface Plan {
    /** Checked again for the actual maker before each blow, including the one that locks the joint. */
    default boolean maySeat(net.minecraft.server.level.ServerPlayer maker) { return true; }

    /** Maximum lean after a zero-based drive. Ordinary plans grade any fit. */
    default int tolerance(int drive) { return Integer.MAX_VALUE; }

    /** Re-seating the same piece must not mint crafting XP. */
    default boolean trains() { return true; }

    /** Stable id the bench remembers its choice by. */
    ResourceLocation id();

    Item output();

    /** The graded parts in the order the output wants them; fittings laid with them are consumed but not graded. */
    List<ItemStack> ordered();

    /** What the bench shows hanging over the parts: the output, ungraded. Empty if it can't be made of them. */
    ItemStack build();

    /** The output once the joint locks with this fit, carrying its grade; empty if it can't be made. */
    ItemStack finish(ForgeQuality fit);

    /**
     * What else comes off the bench with the output when the joint locks: nothing for a tool; a salvage's other parts
     * (station/SalvagePlans, #2415). Read after {@link #finish}.
     */
    default List<ItemStack> byproducts() { return List.of(); }

    /** Only at completion. A plan can recover waste without rolling for previews. */
    default List<ItemStack> byproducts(net.minecraft.server.level.ServerPlayer maker) { return byproducts(); }

    /** The skill assembling it trains: Smithing for tools, Gunsmithing for guns (#548). */
    default com.cybersicilian.exile.rules.Skill skill() { return com.cybersicilian.exile.rules.Skill.SMITHING; }

    /**
     * A niche act the bench also credits when the joint locks, its row in {@code act_xp} saying which skill: a
     * salvage trains Salvage (#1008). None for a plain build.
     */
    default java.util.Optional<ResourceLocation> act() { return java.util.Optional.empty(); }
}
