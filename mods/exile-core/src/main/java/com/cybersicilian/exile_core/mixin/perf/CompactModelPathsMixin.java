package com.cybersicilian.exile_core.mixin.perf;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Dynamic model loading retains the listing's suppliers until the next reload. Share the listing
 * root and the ID's relative path instead of retaining a second path tree for each model (#3709).
 * Keep the exact pack and filesystem chosen during enumeration, including overlays.
 */
@Mixin(PathPackResources.class)
abstract class CompactModelPathsMixin {
    @Unique private static final boolean exile$compactModelPaths = Boolean.getBoolean("exilecraft.compact");

    @ModifyExpressionValue(method = "lambda$listPath$5", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/IoSupplier;"
                    + "create(Ljava/nio/file/Path;)Lnet/minecraft/server/packs/resources/IoSupplier;"))
    private static IoSupplier<InputStream> exile$deferPath(IoSupplier<InputStream> original,
            Path root, String namespace, PackResources.ResourceOutput output, Path listed,
            @Local ResourceLocation id) {
        if (!exile$compactModelPaths) return original;
        String path = id.getPath();
        if (!path.startsWith("models/") || !path.endsWith(".json") || !listed.equals(root.resolve(path))) {
            return original;
        }
        return () -> Files.newInputStream(root.resolve(path));
    }
}
