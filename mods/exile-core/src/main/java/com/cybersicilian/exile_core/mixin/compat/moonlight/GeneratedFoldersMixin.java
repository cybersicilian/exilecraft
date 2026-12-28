package com.cybersicilian.exile_core.mixin.compat.moonlight;

import com.cybersicilian.exile_core.client.optional.GeneratedFolders;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.io.InputStream;
import com.cybersicilian.exile_core.client.perf.ModelFile;
import java.nio.file.Path;
import net.mehvahdjukaar.moonlight.api.misc.ResourceLocationSearchTrie;
import net.mehvahdjukaar.moonlight.api.resources.pack.FastSearchPathPackResources;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FastSearchPathPackResources.class, remap = false)
abstract class GeneratedFoldersMixin {
    @Shadow @Final private Path root;
    @Shadow @Final @Mutable private ResourceLocationSearchTrie searchTrie;

    @Unique private Path exile$modelRoot;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0, allow = 1)
    private void exile$finishIndex(CallbackInfo ci) {
        searchTrie = GeneratedFolders.freeze(searchTrie);
        if (searchTrie instanceof GeneratedFolders)
            exile$modelRoot = root.resolve(PackType.CLIENT_RESOURCES.getDirectory()).resolve("everycomp");
    }

    // ModernFix retains the listing. Capture the existing path string and pack instead of
    // another absolute Path for every generated model. Keep Moonlight's regular-file guard.
    @ModifyExpressionValue(method = "lambda$listResources$4", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/IoSupplier;"
                    + "create(Ljava/nio/file/Path;)Lnet/minecraft/server/packs/resources/IoSupplier;"))
    private IoSupplier<InputStream> exile$generatedModel(IoSupplier<InputStream> original, PackType type,
            PackResources.ResourceOutput output, ResourceLocation id, @Local Path listed) {
        String path = id.getPath();
        if (!(searchTrie instanceof GeneratedFolders) || type != PackType.CLIENT_RESOURCES
                || !id.getNamespace().equals("everycomp") || !path.startsWith("models/") || !path.endsWith(".json"))
            return original;
        Path directory = exile$modelRoot;
        if (!directory.resolve(path).equals(listed)) return original;
        return new ModelFile(directory, path);
    }
}
