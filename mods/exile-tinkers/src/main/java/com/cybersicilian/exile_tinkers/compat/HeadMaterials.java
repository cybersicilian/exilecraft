package com.cybersicilian.exile_tinkers.compat;

import java.util.List;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/**
 * The material-tag test behind the pack's material lines (#65 Foundry stone, #929 the Act 8 tier): does any head part
 * of a Tinkers tool belong to a material tag. Data decides the line; this only reads the tool.
 */
public final class HeadMaterials {
    private HeadMaterials() {
    }

    /** Check each constituent, including a wooden grip on a metal tool. */
    static boolean splinters(ItemStack stack) {
        if (!(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) return false;
        for (var part : ToolStack.from(stack).getMaterials().getList()) {
            String name = part.getId().getPath();
            if (name.equals("wood") || name.endsWith("wood") || name.equals("bamboo")
                    || name.equals("bone") || name.endsWith("_bone")) return true;
        }
        return false;
    }

    /** True when the stack is a built Tinkers tool and any of its head parts is a material in {@code tag}. */
    public static boolean anyHeadIn(ItemStack stack, TagKey<IMaterial> tag) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        List<MaterialStatsId> statTypes = ToolMaterialHook.stats(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        for (int i = 0; i < statTypes.size() && i < materials.size(); i++) {
            if (HeadMaterialStats.ID.equals(statTypes.get(i)) && registry.isInTag(materials.get(i).getId(), tag)) {
                return true;
            }
        }
        return false;
    }
}
