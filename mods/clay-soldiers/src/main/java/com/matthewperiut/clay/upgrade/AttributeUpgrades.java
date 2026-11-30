package com.matthewperiut.clay.upgrade;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Adds and removes the flat attribute bonus an upgrade grants. */
public final class AttributeUpgrades {
    private AttributeUpgrades() {
    }

    public static void add(SoldierDollEntity soldier, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = soldier.getAttribute(attribute);
        if (instance != null && !instance.hasModifier(id)) {
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public static void remove(SoldierDollEntity soldier, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = soldier.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }
}
