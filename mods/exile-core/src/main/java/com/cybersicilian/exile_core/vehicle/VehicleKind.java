package com.cybersicilian.exile_core.vehicle;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * The hand- and animal-drawn vehicles a town or a road can have, by entity id, so callers name them without
 * depending on the mod that adds them. Smallest first: a wheelbarrow is pushed by one person, the hand cart is pulled
 * by one, the supply and animal carts are drawn by a horse, donkey, mule or llama.
 */
public enum VehicleKind {
    /** One wheel, pushed ahead; tips its load into a container (Exile Core, compat/astikor). */
    WHEELBARROW("exile_core:wheelbarrow", true),
    /** Two wheels, pulled behind by a person (AstikorCarts). */
    HAND_CART("astikorcartsredux:hand_cart", true),
    /** A draft animal's goods cart (AstikorCarts). */
    SUPPLY_CART("astikorcartsredux:supply_cart", false),
    /** A draft animal's livestock cart (AstikorCarts). */
    ANIMAL_CART("astikorcartsredux:animal_cart", false);

    public final ResourceLocation entity;
    /** Drawn by a person rather than a draft animal. */
    public final boolean byHand;

    VehicleKind(String entity, boolean byHand) {
        this.entity = ResourceLocation.parse(entity);
        this.byHand = byHand;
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
