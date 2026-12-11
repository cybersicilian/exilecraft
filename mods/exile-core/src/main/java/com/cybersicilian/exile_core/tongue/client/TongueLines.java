package com.cybersicilian.exile_core.tongue.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * A tongue's own line files (docs/languages.md § Line files): {@code assets/<ns>/tongues/<tongue>.json}, a lang key to
 * the whole line as that tongue says it, in its own word order with its own particles, each word written with the word
 * of ours it stands for ({@code ~|bread}, Tongue's glossed form). Written by {@code tools/conlang/tongue_lines.py} from
 * the tongue's grammar (tools/conlang/tongues/&lt;tongue&gt;.txt) and the lang file. A line a speaker of the tongue says
 * by a key in its file is heard from that line, whole, instead of word for word in our order; the words the listener
 * knows still come through in plain letters. Every mod may add a file of its own; later files add to earlier ones.
 */
public final class TongueLines extends SimpleJsonResourceReloadListener {
    private static final Pattern ARG = Pattern.compile("%(?:(\\d+)\\$)?s");
    private static volatile Map<String, Map<String, String>> lines = Map.of();

    private TongueLines() { super(new Gson(), "tongues"); }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(new TongueLines()));
    }

    /** {@code line} as {@code tongue} says it, with its values filled in; empty when the tongue has no line for it. */
    public static Optional<String> of(String tongue, Component line) {
        if (!(line.getContents() instanceof TranslatableContents tc)) return Optional.empty();
        String template = lines.getOrDefault(tongue, Map.of()).get(tc.getKey());
        if (template == null) return Optional.empty();
        Object[] args = tc.getArgs();
        Matcher m = ARG.matcher(template);
        StringBuilder out = new StringBuilder();
        int next = 0;
        while (m.find()) {
            int i = m.group(1) != null ? Integer.parseInt(m.group(1)) - 1 : next++;
            Object a = i >= 0 && i < args.length ? args[i] : "";
            m.appendReplacement(out, Matcher.quoteReplacement(a instanceof Component c ? c.getString() : String.valueOf(a)));
        }
        m.appendTail(out);
        return Optional.of(out.toString());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Map<String, String>> next = new HashMap<>();
        files.forEach((id, json) -> {
            if (!json.isJsonObject()) return;
            Map<String, String> own = next.computeIfAbsent(id.getPath(), k -> new HashMap<>());
            json.getAsJsonObject().entrySet().forEach(e -> {
                if (e.getValue().isJsonPrimitive()) own.put(e.getKey(), e.getValue().getAsString());
            });
        });
        lines = Map.copyOf(next);
    }
}
