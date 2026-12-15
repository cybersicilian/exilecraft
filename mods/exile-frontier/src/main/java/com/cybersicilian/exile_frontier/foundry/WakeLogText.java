package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The text of the books the Foundry lays on lecterns, from {@code data/<ns>/exile/wake_log/<name>.json}:
 * <pre>{ "title": "exile_frontier.wake_log.title", "author": "The Foundry",
 *   "pages": ["exile_frontier.wake_log.page.1", "exile_frontier.wake_log.page.2"] }</pre>
 * Title and pages are translation keys, so the words live in the lang file and change without code; the page
 * list (how many, in what order) is read when the Foundry is built. {@link #WAKE_HALL} is the Wake Hall's log.
 *
 * <p>A book may also list {@code "entries": [{"flag": "boss/archon", "page": "..."}]}: pages the Pod Log adds to
 * the lectern's book once the world flag is set ({@link PodLog}, #3454).
 */
public final class WakeLogText extends SimpleJsonResourceReloadListener {
    public static final WakeLogText INSTANCE = new WakeLogText();
    public static final ResourceLocation WAKE_HALL = ExileFrontier.id("wake_hall");

    /** One book: its title key, author line and page keys, and the pages a world flag adds. */
    public record Book(String title, String author, List<String> pages, List<Entry> entries) {
    }

    /** A page the book gains once {@code flag} is set in the world. */
    public record Entry(String flag, String page) {
    }

    private final Map<ResourceLocation, Book> books = new HashMap<>();

    private WakeLogText() {
        super(new Gson(), "exile/wake_log");
    }

    /** The named book, or a one-page stand-in if its file is missing. */
    public Book get(ResourceLocation id) {
        Book book = books.get(id);
        return book != null ? book
                : new Book("exile_frontier.wake_log.title", "The Foundry", List.of("exile_frontier.wake_log.page.1"), List.of());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        books.clear();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                List<String> pages = new ArrayList<>();
                for (JsonElement p : o.getAsJsonArray("pages")) {
                    pages.add(p.getAsString());
                }
                if (pages.isEmpty()) {
                    throw new IllegalArgumentException("no pages");
                }
                List<Entry> entries = new ArrayList<>();
                if (o.has("entries")) {
                    for (JsonElement e : o.getAsJsonArray("entries")) {
                        JsonObject entry = e.getAsJsonObject();
                        entries.add(new Entry(entry.get("flag").getAsString(), entry.get("page").getAsString()));
                    }
                }
                books.put(file, new Book(o.has("title") ? o.get("title").getAsString() : "exile_frontier.wake_log.title",
                        o.has("author") ? o.get("author").getAsString() : "The Foundry", pages, entries));
            } catch (RuntimeException ex) {
                ExileFrontier.LOG.error("Bad wake log {}: {}", file, ex.getMessage());
            }
        });
    }
}
