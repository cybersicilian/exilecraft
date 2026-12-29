package com.cybersicilian.exile_core.geo.client;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.geo.GeoText;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The client's side of the globe's coordinates (docs/globe.md § Coordinates): forgets a server's frames on leaving
 * it, and writes vanilla's debug screen's position lines as latitude, longitude and altitude. BetterF3, which the
 * pack runs, draws its own screen; Exile Compat rewrites its coordinates the same way ({@code betterf3.CoordsModuleMixin}).
 */
public final class GeoClient {
    private static final String XYZ = "XYZ: ";
    private static final String BLOCK = "Block: ";

    private GeoClient() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> GeoFrames.clearClient());
        NeoForge.EVENT_BUS.addListener(GeoClient::debugText);
    }

    /** The camera's frame on this client, or null when its dimension is off the globe. */
    public static @Nullable Geo.Frame cameraFrame(Entity camera) {
        return GeoFrames.client(camera.level().dimension().location());
    }

    /** One readout for F3 and optional diagnostic overlays. */
    public static String position(Geo.Frame frame, Entity camera) {
        GeoText.Parts p = GeoText.parts(frame, camera.getX(), camera.getY(), camera.getZ(), GeoText.PRECISE, 3);
        return "Lat/Long/Alt: " + p.joined(" / ");
    }

    private static void debugText(CustomizeGuiOverlayEvent.DebugText e) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null) {
            return;
        }
        Geo.Frame frame = cameraFrame(camera);
        if (frame != null) {
            rewrite(e.getLeft(), frame, camera);
        }
    }

    /** Vanilla's {@code XYZ: x / y / z} and {@code Block: x y z [in chunk]} lines, as places on the globe. */
    static void rewrite(List<String> lines, Geo.Frame frame, Entity camera) {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith(XYZ)) {
                lines.set(i, position(frame, camera));
            } else if (line.startsWith(BLOCK)) {
                BlockPos b = camera.blockPosition();
                int chunk = line.indexOf('[');
                String inChunk = chunk < 0 ? "" : " " + line.substring(chunk);
                lines.set(i, BLOCK + GeoText.block(frame, b.getX(), b.getY(), b.getZ(), GeoText.BLOCK).joined(" / ") + inChunk);
            }
        }
    }
}
