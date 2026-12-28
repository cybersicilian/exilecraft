package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Superb Warfare 0.8.9.2 checks these names on each draw. Keep its parsing and visibility decisions. */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.client.ItemModelHelper", remap = false)
abstract class AttachmentNameMixin {
    // Fixed vocabulary only. Model names from resource packs cannot grow this table.
    @Unique private static final Map<String, String[]> exile$parts = exile$attachmentParts();

    @Unique
    private static Map<String, String[]> exile$attachmentParts() {
        var parts = new HashMap<String, String[]>();
        for (var prefix : List.of("Scope", "Barrel", "Grip", "Stock", "Magazine", "AmmoType")) {
            parts.put(prefix, new String[]{prefix});
            for (var index : List.of("0", "1", "2", "3"))
                parts.put(prefix + index, new String[]{prefix, index});
        }
        parts.put("Barrel_hide", new String[]{"Barrel_hide"});
        return Map.copyOf(parts);
    }

    @WrapOperation(method = {
            "splitBoneName(Lsoftware/bernie/geckolib/cache/object/GeoBone;Ljava/lang/String;"
                    + "Lcom/atsuishio/superbwarfare/data/gun/subdata/Attachment;"
                    + "Lcom/atsuishio/superbwarfare/data/gun/value/AttachmentType;)V",
            "splitBoneName(Lsoftware/bernie/geckolib/cache/object/GeoBone;Ljava/lang/String;I)V",
            "splitAndHideBone", "splitAndHideBoneAmmoType"},
            at = @At(value = "INVOKE", target = "Ljava/lang/String;split(Ljava/lang/String;)[Ljava/lang/String;"),
            require = 0, allow = 4)
    private static String[] exile$splitAttachment(String name, String regex, Operation<String[]> original) {
        if (!"(?<=\\D)(?=\\d)".equals(regex)) return original.call(name, regex);
        var parts = exile$parts.get(name);
        // Each caller still receives a fresh array. Only immutable strings are shared.
        return parts == null ? original.call(name, regex) : parts.clone();
    }
}
