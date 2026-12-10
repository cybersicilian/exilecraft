package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.weather.DawnMist;
import com.cybersicilian.exile_core.sky.client.SkyMist;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.RainSync;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Dawn mist (#1784, {@link DawnMist}): in low, humid, cool ground the fog closes to a soft grey while the sun comes up,
 * and the hill above stands clear. Read once a second from the heightmap round the camera. Only ever nearer than the fog
 * already there, so the cloud deck, act staging and other mods' thicker fog win. Exile Lantern draws the same mist from
 * {@link SkyMist}, per pixel, so from a hill you see it lying in the valley.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class DawnMistClient {
    /** The nearest the thickest mist closes in, blocks. */
    static final float CLOSEST = 36f;
    /** How far round the camera the ground is read: a near ring for the floor, a far one for the valley's sides. */
    private static final int NEAR = 12, FAR = 56, SPOKES = 8;
    /** How thick the mist stands over the valley floor. */
    private static final double DEPTH = 7;
    /** Rain this long ago (seconds) no longer wets the ground. */
    private static final double DRIES = 1200;

    private static double thick, top, wantThick, wantTop;

    private DawnMistClient() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            if (level == null) {
                RainSync.clear();
            }
            thick = wantThick = 0;
            SkyMist.set(0, 0);
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        if (mc.player.tickCount % 20 == 0) {
            read(level, BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition()));
        }
        thick += (wantThick - thick) * 0.02;
        top += (wantTop - top) * 0.05;
        SkyMist.set(thick < 0.005 ? 0 : thick, top);
    }

    private static void read(ClientLevel level, BlockPos at) {
        wantThick = 0;
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        // Cheapest first: only at dawn is any ground read.
        float t = level.getTimeOfDay(1f);
        double sin = Math.cos(t * Math.PI * 2);
        if (t < 0.5f || DawnMist.strength(sin, true, 1, 8, 0, 64) <= 0) {
            return;
        }
        double floor = ring(level, at, NEAR), rim = ring(level, at, FAR);
        if (Double.isNaN(floor) || Double.isNaN(rim)) {
            return;
        }
        BlockPos ground = at.atY((int) floor);
        RoomClimate.Outdoor air = RoomClimates.outdoor(level, ground);
        double since = RainSync.secondsSince(), wet = since < 0 ? 0 : 1 - Math.min(1, since / DRIES);
        wantThick = DawnMist.strength(sin, true, air.humidity(), air.tempC(), wet, rim - floor);
        double to = floor + DEPTH;
        if (thick < 0.01) {
            top = to;
        }
        wantTop = to;
    }

    /** The mean ground height on a ring round a column, or NaN where less than half of it is loaded. */
    private static double ring(ClientLevel level, BlockPos at, int radius) {
        double sum = 0;
        int n = 0;
        for (int i = 0; i < SPOKES; i++) {
            double a = Math.PI * 2 * i / SPOKES;
            int x = at.getX() + (int) Math.round(Math.cos(a) * radius), z = at.getZ() + (int) Math.round(Math.sin(a) * radius);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            sum += level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            n++;
        }
        return n * 2 < SPOKES ? Double.NaN : sum / n;
    }

    private static double round(Camera camera) {
        return thick < 0.005 ? 0 : thick * DawnMist.at(camera.getPosition().y, top);
    }

    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    static void fog(ViewportEvent.RenderFog event) {
        double m = event.getType() == FogType.NONE && event.getMode() == FogRenderer.FogMode.FOG_TERRAIN ? round(event.getCamera()) : 0;
        if (m <= 0) {
            return;
        }
        float far = (float) Mth.lerp(m, event.getFarPlaneDistance(), Math.min(CLOSEST, event.getFarPlaneDistance()));
        event.setFarPlaneDistance(far);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), Mth.lerp((float) m, event.getNearPlaneDistance(), 2f)));
        event.setCanceled(true);
    }

    /** The mist takes the sky's light: grey before the sun, pale once it is up. */
    @SubscribeEvent
    static void colour(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        double m = level == null || event.getCamera().getFluidInCamera() != FogType.NONE ? 0 : round(event.getCamera()) * 0.6;
        if (m <= 0) {
            return;
        }
        float light = level.getSkyDarken((float) event.getPartialTick());
        event.setRed((float) Mth.lerp(m, event.getRed(), 0.78f * light));
        event.setGreen((float) Mth.lerp(m, event.getGreen(), 0.81f * light));
        event.setBlue((float) Mth.lerp(m, event.getBlue(), 0.83f * light));
    }
}
