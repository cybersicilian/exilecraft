package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;

/** Puts a lever set's attribute modifiers on a player as transient modifiers under one id prefix. */
final class Modifiers {
    private Modifiers() {}

    /** Removes every modifier under {@code prefix} and adds {@code mods} in its place. */
    static void replace(Player p, String prefix, List<Effects.AttributeMod> mods) {
        BuiltInRegistries.ATTRIBUTE.holders().forEach(h -> {
            AttributeInstance inst = p.getAttribute(h);
            if (inst == null) return;
            for (AttributeModifier m : List.copyOf(inst.getModifiers())) {
                if (m.id().getNamespace().equals(ExileCore.MODID) && m.id().getPath().startsWith(prefix)) inst.removeModifier(m.id());
            }
        });
        for (int i = 0; i < mods.size(); i++) {
            Effects.AttributeMod mod = mods.get(i);
            ResourceLocation attr = ResourceLocation.tryParse(mod.attribute());
            Holder<Attribute> holder = attr == null ? null : BuiltInRegistries.ATTRIBUTE.getHolder(attr).orElse(null);
            AttributeInstance inst = holder == null ? null : p.getAttribute(holder);
            if (inst == null) {
                ExileCore.LOGGER.warn("Character lever names an attribute players lack: {}", mod.attribute());
                continue;
            }
            inst.addTransientModifier(new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, prefix + i),
                    mod.amount(), operation(mod.operation())));
        }
    }

    private static AttributeModifier.Operation operation(Effects.Operation op) {
        return switch (op) {
            case ADD_VALUE -> AttributeModifier.Operation.ADD_VALUE;
            case ADD_MULTIPLIED_BASE -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case ADD_MULTIPLIED_TOTAL -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        };
    }
}
