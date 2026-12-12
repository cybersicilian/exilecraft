package com.cybersicilian.exile_core.music.client;

import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.ExileMusic.Wanted;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Client pacing for exile/ambient. Keep the ground piece through biome changes, then choose a bed at the new spot. */
final class AmbientScore {
    static final boolean INSTALLED = ModList.get().isLoaded("exile_ambient");
    private static final ResourceLocation DARK = ExileMusic.track("d12");
    private static final String[] BEDS = {"a01", "a02", "a03", "a04", "a05", "a06", "a07", "a08", "a09", "a10"};
    private static ClientLevel level;
    private static int gap;

    private AmbientScore() {}

    static void reset() {
        level = null;
        gap = 0;
    }

    static Wanted route(Minecraft mc, Wanted want, Wanted now, boolean ended, int breath) {
        boolean moved = mc.level != level;
        if (moved) {
            level = mc.level;
            gap = 0;
        }
        if (want == null || want.layer() != MusicLayer.GROUND || mc.player == null) return want;
        boolean night = LocalSky.isNightAt(level, mc.player.blockPosition());
        if (night && level.dimension() == Level.OVERWORLD && LocalSky.localDayAt(level, mc.player.blockPosition()) <= 0) {
            return new Wanted(MusicLayer.GROUND, ExileMusic.SILENCE);
        }
        if (!moved && now != null && now.layer() == MusicLayer.GROUND && !now.track().equals(ExileMusic.SILENCE)) {
            if (!ended) return now;
            gap = gapTicks(now.track().getPath(), level);
        }
        if (gap > 0) gap--;
        if (want.track().getPath().equals("music.a03.loop")) {
            String id = level.isRaining() ? "a12.loop" : night ? "a04.loop" : "a03.loop";
            return new Wanted(MusicLayer.BED, ExileMusic.track(id));
        }
        if (gap == 0 && breath == 0) return want;
        String bed = bed(want.track().getPath(), night, level.isRaining());
        if (bed != null && !want.track().equals(DARK)) {
            ResourceLocation sound = ExileMusic.track(bed + ".loop");
            if (mc.getSoundManager().getSoundEvent(sound) != null) return new Wanted(MusicLayer.BED, sound);
        }
        return new Wanted(MusicLayer.BED, ExileMusic.SILENCE);
    }

    /** Only cuts with an independent opening before the first loop. Other masters already contain their reveals. */
    static boolean sectioned(ResourceLocation sound) {
        return sound.getNamespace().equals("exile_core") && switch (sound.getPath()) {
            case "music.b01", "music.b02", "music.b03", "music.b04", "music.b05", "music.b07", "music.b08" -> true;
            default -> false;
        };
    }

    private static int ring(String path) {
        return switch (path) {
            case "music.o01", "music.o02", "music.o03", "music.o04" -> 0;
            case "music.o05", "music.o06", "music.o07", "music.o08" -> 1;
            case "music.o09", "music.o10", "music.o11", "music.o12", "music.o13" -> 2;
            case "music.o14", "music.o15", "music.o16" -> 3;
            case "music.o17", "music.o18" -> 4;
            default -> -1;
        };
    }

    static String bed(String path, boolean night, boolean rain) {
        int ring = ring(path);
        if (ring >= 0) return rain ? "a12" : BEDS[ring * 2 + (night ? 1 : 0)];
        return switch (path) {
            case "music.u01" -> "a13";
            case "music.d01" -> "a14";
            case "music.d06" -> "a15";
            case "music.d07" -> "a16";
            default -> null;
        };
    }

    private static int gapTicks(String path, ClientLevel level) {
        int band = ring(path);
        int min = switch (band) {
            case 0 -> 4;
            case 1, 2 -> 3;
            default -> path.equals("music.u04") ? 6 : 2;
        };
        int max = switch (band) {
            case 0 -> 8;
            case 1 -> 6;
            case 2 -> 5;
            default -> path.equals("music.u04") ? 10 : 4;
        };
        return 1200 * min + level.random.nextInt(1200 * (max - min));
    }
}
