package com.cybersicilian.exile_core.mixin.compat.punchy;

import com.cybersicilian.exile_core.client.optional.PunchyExportSnapshot;
import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.google.common.base.Enums;
import com.google.gson.JsonIOException;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import punchy.client.renderer.layer.VanillaFirstPersonItemLayer.ToolKind;
import punchy.config.PunchyTuningConfig;
import punchy.config.PunchyTuningConfig.Data;

/**
 * Avoid allocations in two parts of the client tuning reload.
 * 3.2c stores a second full snapshot after loadAndApplyBase. Only p30aWriteExport reads this one.
 * Leave the live rules, other copies, editing, save and export code intact.
 */
@Mixin(value = PunchyTuningConfig.class, remap = false)
abstract class CompactTuningMixin {
    // Ordinary group selectors can miss the enum lookup. Avoid an exception per non-match.
    // The caller keeps the kind override, whitespace, ROOT casing and null behavior.
    @WrapOperation(method = "resolvePatternKind(Ljava/lang/String;Lpunchy/config/PunchyTuningConfig$GroupEntry;)"
            + "Lpunchy/client/renderer/layer/VanillaFirstPersonItemLayer$ToolKind;",
            at = @At(value = "INVOKE", target = "Lpunchy/client/renderer/layer/VanillaFirstPersonItemLayer$ToolKind;"
                    + "valueOf(Ljava/lang/String;)Lpunchy/client/renderer/layer/VanillaFirstPersonItemLayer$ToolKind;"),
            require = 0, allow = 1)
    private static ToolKind exile$lookupKind(String name, Operation<ToolKind> original) {
        if (!PerfProfiles.compact()) return original.call(name);
        return Enums.getIfPresent(ToolKind.class, name).or(ToolKind.INGREDIENT);
    }

    @WrapOperation(method = "loadAndApply(Lnet/minecraft/server/packs/resources/ResourceManager;)Z",
            at = @At(value = "INVOKE", target = "Lpunchy/config/PunchyTuningConfig;copyData("
                    + "Lpunchy/config/PunchyTuningConfig$Data;)Lpunchy/config/PunchyTuningConfig$Data;"),
            require = 0, allow = 1)
    private static Data exile$smallExport(Data source, Operation<Data> original) {
        if (PerfProfiles.compact() && source != null && source.itemSpecific != null
                && source.itemSpecific.size() >= 1024) {
            try {
                return PunchyExportSnapshot.copy(source);
            } catch (IOException | JsonIOException ex) {
                // Encoding failed, e.g. a non-Unicode rename. Punchy can still copy its own tree.
            }
        }
        return original.call(source);
    }
}
