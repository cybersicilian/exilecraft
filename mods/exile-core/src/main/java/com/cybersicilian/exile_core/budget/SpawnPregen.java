package com.cybersicilian.exile_core.budget;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.update.WorldUpdates;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Pregenerates the heart of the disc on a dedicated server, once per world, through Chunky (#1317). 1.21.1 generates
 * chunks through one serial queue, so players flying or teleporting into new land outrun it and the server stalls on
 * each missing chunk. A world's first start queues a Chunky task over a circle round the Foundry (the disc's centre,
 * 0 0; the world is a disc, 2026-12-01), worked from the centre outward; later starts resume it if a restart cut it
 * short (Chunky answers that nothing is left otherwise). Singleplayer is left alone: a pregen there would hold up
 * world creation, and its single player rarely outruns generation on foot.
 *
 * <p>The marker records the newest Overworld world update the pass ran under (#1563). When a release brings a newer
 * one, the next start runs a fresh pass: Chunky sees land nothing used as missing ({@code world.update.RegenScanner}),
 * generates it afresh ahead of players, and skips the rest.
 */
public final class SpawnPregen {
    /** The circle's radius, in blocks: the Wake and the Settling's near edge, about 37,000 chunks. */
    private static final int RADIUS = 1728;
    private static final String MARKER = "exile_spawn_pregen";
    private static final String EPOCH = "world_update_epoch=";

    private SpawnPregen() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer()));
    }

    private static void start(MinecraftServer server) {
        if (!server.isDedicatedServer() || !ModList.get().isLoaded("chunky")) return;
        Path marker = server.getWorldPath(LevelResource.ROOT).resolve(MARKER);
        int epoch = WorldUpdates.ledger().latest(Level.OVERWORLD.location().toString());
        boolean again = Files.exists(marker);
        if (again && markedEpoch(marker) >= epoch) {
            run(server, "chunky continue");
            return;
        }
        run(server, "chunky world minecraft:overworld");
        run(server, "chunky center 0 0");
        run(server, "chunky shape circle");
        run(server, "chunky pattern concentric");
        run(server, "chunky radius " + RADIUS);
        run(server, "chunky quiet 60");
        run(server, "chunky start");
        if (again) run(server, "chunky confirm"); // a saved pass makes Chunky ask before starting a new one
        try {
            Files.writeString(marker, EPOCH + epoch + "\nChunky spawn pregen queued (#1317)\n");
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Exile budget: could not mark the spawn pregen as queued", ex);
        }
        ExileCore.LOGGER.info("Exile budget: pregenerating a circle of {} blocks round the Foundry through Chunky (#1317){}",
                RADIUS, again ? ", again for world update " + epoch : "");
    }

    /** The world update epoch a marker's pass ran under; 0 for a marker written before world updates (#1563). */
    private static int markedEpoch(Path marker) {
        try {
            for (String line : Files.readAllLines(marker)) {
                if (line.startsWith(EPOCH)) return Integer.parseInt(line.substring(EPOCH.length()).trim());
            }
        } catch (IOException | NumberFormatException ex) {
            ExileCore.LOGGER.warn("Exile budget: could not read the spawn pregen marker", ex);
        }
        return 0;
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
