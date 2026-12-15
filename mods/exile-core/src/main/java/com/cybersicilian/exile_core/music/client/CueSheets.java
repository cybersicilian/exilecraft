package com.cybersicilian.exile_core.music.client;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The tracks' cue sheets, read on the client (#1256): {@code assets/<mod>/exile_music/<id>.json}, the same file
 * {@code tools/music/cut.py} cuts the track from. The director needs three things from one: the tempo and the bar
 * (so a hand-over can wait for the bar line), and which sections were cut (so a boss's track opens on its
 * {@code intro} and loops its {@code phase1}).
 * <pre>{ "id": "b06", "bpm": 140, "beats_per_bar": 4, "sections": [{"name": "loop", "start": 0.0, "end": 118.3}] }</pre>
 * A track is known by its sound event, {@code exile_core:music.<id>}; a section's is {@code music.<id>.<section>}.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CueSheets implements ResourceManagerReloadListener {
    /** A sheet: beats a minute, beats in a bar, and the names of its sections in order. */
    public record Sheet(String id, double bpm, int beatsPerBar, Set<String> sections) {
        /** One beat, in ticks (not rounded: a bar line is found from the whole count). */
        public double beatTicks() { return 1200.0 / bpm; }

        /** One bar, in ticks. */
        public double barTicks() { return beatTicks() * beatsPerBar; }

        /**
         * Ticks from {@code elapsed} (ticks since the track's first beat) to its next bar line: 0 on a line, and
         * never more than a bar.
         */
        public int toNextBar(long elapsed) {
            double bar = barTicks();
            double into = elapsed % bar;
            return into < 0.5 ? 0 : (int) Math.ceil(bar - into);
        }
    }

    private static volatile Map<String, Sheet> sheets = Map.of();

    private CueSheets() {}

    @SubscribeEvent
    static void register(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener(new CueSheets());
    }

    @Override
    public void onResourceManagerReload(ResourceManager rm) {
        Map<String, Sheet> out = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file
                : rm.listResources("exile_music", p -> p.getPath().endsWith(".json")).entrySet()) {
            try (Reader in = file.getValue().openAsReader()) {
                Sheet sheet = parse(JsonParser.parseReader(in).getAsJsonObject());
                out.put(sheet.id(), sheet);
            } catch (Exception ex) {
                ExileCore.LOGGER.error("Bad cue sheet {}: {}", file.getKey(), ex.getMessage());
            }
        }
        sheets = Map.copyOf(out);
    }

    static Sheet parse(JsonObject o) {
        double bpm = GsonHelper.getAsDouble(o, "bpm");
        int beats = GsonHelper.getAsInt(o, "beats_per_bar", 4);
        if (bpm <= 0 || beats <= 0) throw new IllegalArgumentException("bpm and beats_per_bar must be positive");
        Set<String> names = new LinkedHashSet<>();
        for (JsonElement s : GsonHelper.getAsJsonArray(o, "sections")) {
            names.add(GsonHelper.getAsString(s.getAsJsonObject(), "name"));
        }
        return new Sheet(GsonHelper.getAsString(o, "id").toLowerCase(Locale.ROOT), bpm, beats, Set.copyOf(names));
    }

    /** The track id in a music sound event's path ({@code music.b06.phase2} is {@code b06}), or null for another sound. */
    @Nullable
    public static String trackId(ResourceLocation sound) {
        String path = sound.getPath();
        if (!path.startsWith("music.")) return null;
        int end = path.indexOf('.', 6);
        return end < 0 ? path.substring(6) : path.substring(6, end);
    }

    /** The section in a music sound event's path ({@code music.b06.phase2} is {@code phase2}), or "" for the whole track. */
    public static String section(ResourceLocation sound) {
        String path = sound.getPath();
        int end = path.startsWith("music.") ? path.indexOf('.', 6) : -1;
        return end < 0 ? "" : path.substring(end + 1);
    }

    /** The sheet of the track this sound event belongs to, or null when it has none. */
    @Nullable
    public static Sheet of(ResourceLocation sound) {
        String id = trackId(sound);
        return id == null ? null : sheets.get(id);
    }

    /** True when the two sound events are sections of one track (a boss's phases), or the same sound. */
    public static boolean sameTrack(ResourceLocation a, ResourceLocation b) {
        String ia = trackId(a), ib = trackId(b);
        return ia != null && ia.equals(ib) && a.getNamespace().equals(b.getNamespace());
    }
}
