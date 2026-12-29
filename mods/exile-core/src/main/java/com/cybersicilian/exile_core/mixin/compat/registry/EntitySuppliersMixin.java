package com.cybersicilian.exile_core.mixin.compat.registry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional client targets. The plugin checks each owning mod and the registration method. */
@Pseudo
@Mixin(remap = false, targets = {
        "com.iafenvoy.iceandfire.registry.IafEntities",
        "com.hollingsworth.arsnouveau.setup.registry.ModEntities",
        "vazkii.botania.common.entity.BotaniaEntities",
        "net.mcreator.createatam.init.CreateThingsAndMiscModEntities",
        "rbasamoyai.createbigcannons.index.CBCEntityTypes",
        "com.Polarice3.Goety.common.entities.ModEntityType",
        "mielon.thesift.entity.ModEntities",
        "com.drmangotea.tfmg.registry.TFMGEntityTypes"
})
abstract class EntitySuppliersMixin {}
