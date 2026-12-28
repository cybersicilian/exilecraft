package com.cybersicilian.exile_core.mixin.compat.geckolib;

import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;

/** GeckoLib 4.9.5 materializes UTF-8 files as strings, then wraps them in a StringReader. */
@Mixin(value = FileLoader.class, remap = false)
abstract class StreamGeometryMixin {
    @Inject(method = "loadFile", at = @At("HEAD"), cancellable = true, require = 0, allow = 1)
    private static void exile$streamFile(ResourceLocation id, ResourceManager manager,
            CallbackInfoReturnable<JsonObject> result) {
        if (Boolean.getBoolean("exilecraft.fullGeometryStrings")) return;
        if (!id.getPath().startsWith("animations/") && !id.getPath().startsWith("geo/")) return;
        var resource = CompactAnimationKeys.bundled(manager, id);
        if (resource == null) return;
        JsonObject parsed;
        try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
            parsed = GsonHelper.fromJson(KeyFramesAdapter.GEO_GSON, reader, JsonObject.class);
        } catch (IOException | JsonParseException failure) {
            // Let the regular loader report resource and syntax errors in its usual format.
            return;
        }
        result.setReturnValue(parsed);
    }
}
