package net.minecraft.client.server;

import java.nio.file.Path;
import java.util.Optional;

/** Only the world icon destination, inside the disposable test directory. */
public final class IntegratedServer {
    public Optional<Path> getWorldScreenshotFile() { return Optional.of(Path.of("world-icon.png")); }
}
