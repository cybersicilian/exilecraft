package com.cybersicilian.exile_core.mixin.compat.registry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// Client-only marker. The plugin checks the owning mod and the local supplier sites.
@Pseudo
@Mixin(remap = false, targets = {
        "com.mcwbridges.kikoz.init.BlockInit",
        "com.mcwbridges.kikoz.init.ItemInit",
        "com.mcwdoors.kikoz.init.BlockInit",
        "com.mcwdoors.kikoz.init.ItemInit",
        "com.mcwfurnitures.kikoz.init.BlockInit",
        "com.mcwfurnitures.kikoz.init.ItemInit",
        "com.mcwholidays.kikoz.init.BlockInit",
        "com.mcwholidays.kikoz.init.ItemInit",
        "com.mcwlights.kikoz.init.BlockInit",
        "com.mcwlights.kikoz.init.ItemInit",
        "com.mcwfences.kikoz.init.BlockInit",
        "com.mcwfences.kikoz.init.ItemInit",
        "com.mcwpaths.kikoz.init.BlockInit",
        "com.mcwpaths.kikoz.init.ItemInit",
        "com.mcwstairs.kikoz.init.BlockInit",
        "com.mcwstairs.kikoz.init.ItemInit",
        "com.mcwwindows.kikoz.init.BlockInit",
        "com.mcwwindows.kikoz.init.ItemInit",
        "com.mcwroofs.kikoz.init.BlockInit",
        "com.mcwroofs.kikoz.init.ItemInit",
        "com.mcwtrpdoors.kikoz.init.BlockInit",
        "com.mcwtrpdoors.kikoz.init.ItemInit",
        "com.pam.pamhc2crops.setup.ItemRegistration",
        "com.pam.pamhc2foodcore.setup.Registration",
        "com.pam.pamhc2foodextended.setup.Registration",
        "com.pam.pamhc2trees.init.BlockRegistration",
        "com.pam.pamhc2trees.init.ItemRegistration"
})
abstract class RegistrySuppliersMixin {}
