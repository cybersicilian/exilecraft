package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Static service guidance for the addressed native owner; no machine state is inferred. */
final class DieselServiceReadout {
    private DieselServiceReadout() {}

    static String read(ResourceLocation id, BlockEntity owner) {
        if (owner == null || !"createdieselgenerators".equals(id.getNamespace())) return null;
        String type = owner.getClass().getName();
        return switch (id.getPath()) {
            case "bulk_fermenter" -> type.equals("com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity")
                    ? "Fermenter service • Check the native controller and recipe • Check fluid supply and output space" : null;
            case "large_diesel_engine" -> type.equals("com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlockEntity")
                    ? "Engine service • Check connected sections and controller • Check fuel supply and shaft load" : null;
            default -> null;
        };
    }
}
