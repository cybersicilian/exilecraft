package com.cybersicilian.exile_core.ui.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;
import net.minecraft.network.chat.Component;

public final class InstalledLabel {
    private InstalledLabel() {}
    /** The early window has already resolved the installed receipt into this single line. */
    public static Component packLabel() {
        Path path = FMLPaths.CONFIGDIR.get().resolve("exile_core/pack_version.txt");
        try {
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) <= 128) {
                String label = Files.readString(path).strip();
                if (label.startsWith("Exilecraft ") && label.lines().count() == 1) return Component.literal(label);
            }
        } catch (IOException | SecurityException ignored) {
            // A missing or unreadable label must not block the menu.
        }
        return Component.literal("Exilecraft (unversioned)");
    }
}
