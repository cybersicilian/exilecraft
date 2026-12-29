package com.cybersicilian.exile_core.mixin.compat.registry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional client targets. The plugin checks each owning mod and the registration method. */
@Pseudo
@Mixin(remap = false, targets = {
        "plus.dragons.createdragonsplus.client.ponder.CDPPonderScenes",
        "dev.ithundxr.createnumismatics.registry.NumismaticsPonderScenes",
        "com.simibubi.create.infrastructure.ponder.AllCreatePonderScenes",
        "plus.dragons.createenchantmentindustry.client.ponder.CEIPonderScenes",
        "plus.dragons.createenchantmentindustry.integration.apothic_enchanting.client.ponder.CEIAPonderScenes",
        "plus.dragons.createintegratedfarming.client.ponder.CIFPonderScenes",
        "de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.ponder.ModPonderPlugin",
        "com.pedrorok.hypertube.ponder.HypertubesPonderScenes",
        "de.theidler.create_mobile_packages.index.ponder.CMPPonderScenes",
        "com.tiestoettoet.create_train_parts.infrastructure.ponder.AllCreateTrainPartsPonderScenes",
        "com.mrh0.createaddition.index.CAPonders",
        "rbasamoyai.createbigcannons.ponder.CBCPonderScenes",
        "com.jesz.createdieselgenerators.ponder.CDGPonderPlugin",
        "dev.propulsionteam.propulsionsimulated.ponder.DeltaPonderPlugin",
        "com.github.ysbbbbbb.kaleidoscopecookery.compat.ponder.init.KitchenBlockPonderScreen",
        "petrolpark.mc.library.compat.create.core.client.ponder.PetrolparkCreatePonderScenes",
        "petrolpark.mc.petrolsparts.core.ponder.PetrolsPartsPonderPlugin",
        "com.railwayteam.railways.ponder.CRPonderIndex"
})
abstract class SceneSuppliersMixin {}
