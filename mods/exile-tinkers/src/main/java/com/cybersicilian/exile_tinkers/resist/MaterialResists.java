package com.cybersicilian.exile_tinkers.resist;

import com.cybersicilian.exile.rules.resist.Resists;
import com.cybersicilian.exile.rules.resist.Resists.Part;
import com.cybersicilian.exile_core.resist.Resistances;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.serialization.Codec;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * What a set of Tinkers armour resists by the materials it is made of (docs/resistances.md): a synced registry of tables,
 * {@code data/<ns>/exile_tinkers/material_resists/*.json}, each a material's pips for a whole set. A piece of it carries
 * its share ({@link Resists#piece}).
 */
public record MaterialResists(Map<ResourceLocation, Resists> materials) {
    public static final Codec<MaterialResists> CODEC =
            Codec.unboundedMap(ResourceLocation.CODEC, Resistances.CODEC).xmap(MaterialResists::new, MaterialResists::materials);
    public static final ResourceKey<Registry<MaterialResists>> REGISTRY = ResourceKey.createRegistryKey(ExileTinkers.id("material_resists"));

    public static void register(IEventBus modBus) {
        modBus.addListener((DataPackRegistryEvent.NewRegistry e) -> e.dataPackRegistry(REGISTRY, CODEC, CODEC));
        Resistances.add(MaterialResists::of);
    }

    private static Resists of(ItemStack stack, HolderLookup.Provider registries) {
        Part part = part(stack);
        if (part == null || !ToolStack.isInitialized(stack)) return Resists.NONE;
        var tool = ToolStack.from(stack);
        MaterialNBT parts = tool.getMaterials();
        Set<ResourceLocation> made = new LinkedHashSet<>();
        for (int i = 0; i < parts.size(); i++) made.add(ResourceLocation.parse(parts.get(i).getVariant().getId().toString()));
        Resists base = registries.lookup(REGISTRY).map(tables -> tables.listElements()
                .flatMap(t -> made.stream().map(m -> t.value().materials().getOrDefault(m, Resists.NONE).piece(part)))
                .reduce(Resists.NONE, Resists::plus)).orElse(Resists.NONE);
        if (!com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED || tool.isBroken() || part!=Part.CHEST) return base;
        var actual=slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook.parts(tool.getDefinition());
        for (int i=0;i<actual.size();i++) {
            if (!(actual.get(i) instanceof net.minecraft.world.item.Item plating)) continue;
            var key=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(plating);
            if (!key.toString().equals("tconstruct:chestplate_plating")) continue;
            var surface=com.cybersicilian.exile_tinkers.forge.ComponentMaterials.at(tool,i);
            if (surface.isEmpty()) return base;
            var cold=com.cybersicilian.exile.rules.resist.Resist.COLD;
            if (registries.lookup(REGISTRY).map(tables->tables.listElements().anyMatch(row->
                    made.stream().anyMatch(m->row.value().materials().getOrDefault(m,Resists.NONE)
                            .pips().containsKey(cold)))).orElse(true)) return base;
            double loss=surface.get().thermalLoss();
            return base.plus(new Resists(Map.of(cold,loss>.7?-1:loss<.2?1:0)));
        }
        return base;
    }

    @Nullable
    private static Part part(ItemStack stack) {
        Equipable worn = stack.getItem() instanceof IModifiable ? Equipable.get(stack) : null;
        EquipmentSlot slot = worn == null ? null : worn.getEquipmentSlot();
        return slot == null ? null : switch (slot) {
            case CHEST -> Part.CHEST;
            case LEGS -> Part.LEGS;
            case HEAD -> Part.HEAD;
            case FEET -> Part.FEET;
            default -> null;
        };
    }
}
