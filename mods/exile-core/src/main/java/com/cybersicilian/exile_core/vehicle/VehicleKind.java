package com.cybersicilian.exile_core.vehicle;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * The hand- and animal-drawn vehicles a town or a road can have, by entity id, so callers name them without
 * depending on the mod that adds them. Smallest first: a wheelbarrow is pushed by one person, the hand cart is pulled
 * by one, the supply and animal carts are drawn by a horse, donkey, mule or llama.
 *
 * <p>A goods vehicle's hold is limited Eco's way ({@link Loads}): so many slots, and so much weight in stone blocks.
 * A barrow takes three-quarters of a stack of stone, a hand cart a stack and a half, a supply cart four stacks;
 * loose items fill the slots first, heavy blocks the weight. Slots come in rows of nine.
 */
public enum VehicleKind {
    /** One wheel, pushed ahead; tips its load into a container (Exile Core, compat/astikor). */
    WHEELBARROW("exile_core:wheelbarrow", true, 9, 48),
    /** Two wheels, pulled behind by a person (AstikorCarts). */
    HAND_CART("astikorcartsredux:hand_cart", true, 18, 96),
    /** A draft animal's goods cart (AstikorCarts). */
    SUPPLY_CART("astikorcartsredux:supply_cart", false, 27, 256),
    /** A draft animal's livestock cart (AstikorCarts). */
    ANIMAL_CART("astikorcartsredux:animal_cart", false, 0, 0);

    public final ResourceLocation entity;
    /** Drawn by a person rather than a draft animal. */
    public final boolean byHand;
    /** Slots its hold shows, a multiple of nine; 0 for a vehicle that carries no goods. */
    public final int slots;
    /** The most its hold carries, in stone blocks ({@link Loads}). */
    public final float capacity;

    VehicleKind(String entity, boolean byHand, int slots, float capacity) {
        this.entity = ResourceLocation.parse(entity);
        this.byHand = byHand;
        this.slots = slots;
        this.capacity = capacity;
    }

    /** Whether it carries goods in a hold. */
    public boolean carriesGoods() {
        return slots > 0;
    }

    /** A single cargo in an empty vehicle hits either the slot limit or the weight limit first. */
    public int fits(float each, int stackSize) {
        return (int) Math.min((long) slots * stackSize, LoadArithmetic.room(0, capacity, LoadArithmetic.units(each)));
    }

    /** Extra food energy for a person pulling this load, doubled in a draft animal's shafts. */
    public double haulCost(float load, double blocks) {
        return Math.max(0, blocks) * Math.max(0, load) * (byHand ? 0.5 : 1.0);
    }

    /** The kind of a vehicle entity, if it is one. */
    public static Optional<VehicleKind> of(Entity entity) {
        return byId(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    /** The kind whose entity has this id ("exile_core:wheelbarrow"), as data names it. */
    public static Optional<VehicleKind> byId(ResourceLocation id) {
        for (VehicleKind kind : values()) {
            if (kind.entity.equals(id)) return Optional.of(kind);
        }
        return Optional.empty();
    }
}
