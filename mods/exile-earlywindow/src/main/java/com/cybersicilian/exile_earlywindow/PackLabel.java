package com.cybersicilian.exile_earlywindow;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** One local line for the early window and both FancyMenu layouts, before mods load. */
final class PackLabel {
    private static final String UNKNOWN = "Exilecraft (unversioned)";

    static String load(Path game) {
        if (game == null) return UNKNOWN;
        Path label = game.resolve("config/exile_core/pack_version.txt");
        String staged = read(label, 128).strip();
        // A nightly or test variant can be assigned its final version after packwiz export.
        Path instance = game.toAbsolutePath().normalize().getParent();
        if (instance != null) {
            String receipt = read(instance.resolve(".exilecraft-release.json"), 65536);
            if (!receipt.isEmpty()) {
                try {
                    String title = JsonParser.parseString(receipt).getAsJsonObject().get("title").getAsString();
                    if (valid(title)) {
                        if (!title.equals(staged)) refresh(label, title);
                        return title;
                    }
                } catch (RuntimeException ignored) {
                    // A damaged receipt must never prevent the startup window from opening.
                }
            }
        }
        if (valid(staged)) return staged;
        if (!UNKNOWN.equals(staged)) refresh(label, UNKNOWN);
        return UNKNOWN;
    }

    private static boolean valid(String label) {
        return label.length() <= "Exilecraft ".length() + 64
                && label.matches("Exilecraft [0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?");
    }

    private static String read(Path file, int limit) {
        try {
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.size(file) <= limit) {
                return Files.readString(file);
            }
        } catch (IOException | SecurityException ignored) {
            // Direct imports have no launcher receipt.
        }
        return "";
    }

    private static void refresh(Path label, String title) {
        try {
            Files.createDirectories(label.getParent());
            Files.writeString(label, title, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                    LinkOption.NOFOLLOW_LINKS);
        } catch (IOException | SecurityException ignored) {
            // Read-only install. The early window can still display the receipt.
        }
    }
}
