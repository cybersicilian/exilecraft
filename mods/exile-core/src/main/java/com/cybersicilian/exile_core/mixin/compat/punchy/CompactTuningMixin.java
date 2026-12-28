package com.cybersicilian.exile_core.mixin.compat.punchy;

import com.cybersicilian.exile_core.client.optional.PunchyExportSnapshot;
import com.google.common.base.Enums;
import com.google.gson.JsonIOException;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import punchy.client.renderer.layer.VanillaFirstPersonItemLayer.ToolKind;
import punchy.config.PunchyTuningConfig;
import punchy.config.PunchyTuningConfig.Data;
import punchy.config.PunchyTuningConfig.SpecificEntry;

/** Punchy 3.2c. Keep the live rules and the editor's working copies intact. */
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
        return Enums.getIfPresent(ToolKind.class, name).or(ToolKind.INGREDIENT);
    }

    // Only the five capture sites that populate INITIAL_STATE or BASELINE_STATE.
    // The same helper also creates short-lived working copies during save and export.
    @ModifyExpressionValue(method = {"loadAndApplyBase", "reloadActiveProfileFast", "applyLoadedDefaultsOnly",
            "applyProfileFromFileLight", "rememberBaseline"},
            at = @At(value = "INVOKE", target = "Lpunchy/config/PunchyTuningConfig;captureCurrent()"
                    + "Lpunchy/config/PunchyTuningConfig$Data;"), require = 0, allow = 5)
    private static Data exile$packCapture(Data capture) {
        return PunchyExportSnapshot.packCapture(capture);
    }

    // Four input reads and one null check on the fresh delta. Only the private captures unwrap.
    @ModifyExpressionValue(method = "computeDelta",
            at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
                    target = "Lpunchy/config/PunchyTuningConfig$Data;itemSpecific:Ljava/util/Map;"),
            require = 0, allow = 5)
    private static Map<String, SpecificEntry> exile$compareCapture(Map<String, SpecificEntry> items) {
        return PunchyExportSnapshot.forComparison(items);
    }

    @WrapOperation(method = "loadAndApply(Lnet/minecraft/server/packs/resources/ResourceManager;)Z",
            at = @At(value = "INVOKE", target = "Lpunchy/config/PunchyTuningConfig;copyData("
                    + "Lpunchy/config/PunchyTuningConfig$Data;)Lpunchy/config/PunchyTuningConfig$Data;"),
            require = 0, allow = 1)
    private static Data exile$smallExport(Data source, Operation<Data> original) {
        if (source != null && source.itemSpecific != null
                && source.itemSpecific.size() >= 1024) {
            try {
                return PunchyExportSnapshot.copy(source);
            } catch (IOException | JsonIOException | IllegalArgumentException ex) {
                // Encoding failed, e.g. a non-Unicode rename. Punchy can still copy its own tree.
            }
        }
        return original.call(source);
    }
}
