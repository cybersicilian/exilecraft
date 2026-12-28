package com.cybersicilian.exile_core.client.perf;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.packs.resources.IoSupplier;

/** A file under the exact namespace root chosen by PathPackResources, including pack overlays. */
public record ModelFile(Path root, String path) implements IoSupplier<InputStream> {
    @Override public InputStream get() throws IOException {
        return Files.newInputStream(root.resolve(path));
    }
}
