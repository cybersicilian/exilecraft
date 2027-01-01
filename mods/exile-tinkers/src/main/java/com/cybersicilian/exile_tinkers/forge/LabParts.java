package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile.rules.matter.Material;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/** Inspect the loose part itself. A finished tool's metal, slot and replacement rules stay with HeadFacings. */
final class LabParts {
    private LabParts() {}
    static Optional<Lot> read(ItemStack stack) {
        if (!(stack.getItem() instanceof IToolPart)) return Optional.empty();
        String variant=IMaterialItem.getMaterialFromStack(stack).toString();
        var stamp=stack.get(Forge.FORGED.get());
        String profile=stamp==null?"ungraded":stamp.profile().map(Enum::name).orElse("straight")
                +"+"+stamp.temper().map(Enum::name).orElse("plain");
        int grade=stamp==null?0:Math.min(3,stamp.quality().ordinal());
        return ComponentMaterials.of(variant).map(material->
                new Lot(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),Phase.PART,
                        material.makeup(),grade,profile));
    }

    /** The backing has already matched. Recover only the permanent wear class from the paid surface,
     * independent of server lookups or rollback. No base material, traits or stored charge are copied. */
    static Optional<Material> face(ResourceLocation id) {
        String[] parts=id.getPath().split("/");
        if (parts.length!=3 || !parts[2].matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) return Optional.empty();
        Material.Form form=switch(parts[1]) {
            case "brick" -> Material.Form.BRICK;
            case "glass" -> Material.Form.GLASS;
            case "fired" -> Material.Form.FIRED;
            default -> null;
        };
        return form==null?Optional.empty():Optional.of(new Material(id.toString(),
                Makeup.of(List.of(),List.of("?")),form,0,false));
    }
}
