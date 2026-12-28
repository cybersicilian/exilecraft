package com.cybersicilian.exile_core.mixin.compat.modernfix;

import java.io.InputStream;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Resource.class)
public interface ResourceAccess {
    @Accessor("streamSupplier") IoSupplier<InputStream> exile$modelStream();
    @Accessor("metadataSupplier") IoSupplier<ResourceMetadata> exile$modelMetadata();
}
