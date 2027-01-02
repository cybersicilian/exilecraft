package com.cybersicilian.exile_tinkers;

import com.cybersicilian.exile.rules.genome.BioticLine.Form;
import com.cybersicilian.exile_core.greenhouse.BioticGear;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** Use the pack's wooden head, shaft and plating with a fibre binding or leather maille. */
final class GrownGear implements BioticGear {
    private static final ResourceLocation COAT = ResourceLocation.fromNamespaceAndPath("tconstruct", "plate_chestplate");

    private static MaterialVariant material(String id) {
        return MaterialVariant.of(MaterialVariantId.parse("tconstruct:" + id));
    }

    @Override
    public ItemStack grow(Form form) {
        var item = form == Form.SPEAR ? TinkersItems.SPEAR.get() : BuiltInRegistries.ITEM.get(COAT);
        if (!(item instanceof IModifiable tool)) return ItemStack.EMPTY;
        var wood = material("wood");
        var parts = form == Form.SPEAR ? List.of(wood, wood, material("string")) : List.of(wood, material("leather"));
        return ToolBuildHandler.buildItemFromMaterials(tool, new MaterialNBT(parts));
    }

    @Override
    public boolean worn(ItemStack piece) {
        return (piece.is(TinkersItems.SPEAR.get()) || piece.is(BuiltInRegistries.ITEM.get(COAT)))
                && ToolStack.from(piece).getDamage() > 0;
    }

    @Override
    public void repair(ItemStack piece) {
        ToolStack.from(piece).setDamage(0);
    }
}
