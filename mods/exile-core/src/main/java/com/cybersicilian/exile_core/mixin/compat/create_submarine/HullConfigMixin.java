package com.cybersicilian.exile_core.mixin.compat.create_submarine;

import com.cybersicilian.exile_core.budget.HullSettings;
import java.lang.invoke.MethodHandles;
import java.nio.file.Path;
import java.util.Map;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.maxenonyme.createsubmarine.submarine.config.HullStrengthConfig", remap = false)
abstract class HullConfigMixin {
    @Shadow @Final private static Path CONFIG_PATH;

    @Inject(method = "readConfigFile()Ljava/util/Map;", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void exile$streamRules(CallbackInfoReturnable<Map<String, Object>> result) {
        var entries = HullSettings.read(CONFIG_PATH, MethodHandles.lookup());
        if (entries != null) result.setReturnValue(entries);
    }
}
