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
 */
public final class WakeLogText extends SimpleJsonResourceReloadListener {
    public static final WakeLogText INSTANCE = new WakeLogText();
    public static final ResourceLocation WAKE_HALL = ExileFrontier.id("wake_hall");

    /** One book: its title key, author line and page keys. */
    public record Book(String title, String author, List<String> pages) {
    }

    private final Map<ResourceLocation, Book> books = new HashMap<>();

    private WakeLogText() {
        super(new Gson(), "exile/wake_log");
    }

    /** The named book, or a one-page stand-in if its file is missing. */
    public Book get(ResourceLocation id) {
        Book book = books.get(id);
        return book != null ? book
                : new Book("exile_frontier.wake_log.title", "The Foundry", List.of("exile_frontier.wake_log.page.1"));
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
                books.put(file, new Book(o.has("title") ? o.get("title").getAsString() : "exile_frontier.wake_log.title",
                        o.has("author") ? o.get("author").getAsString() : "The Foundry", pages));
            } catch (RuntimeException ex) {
                ExileFrontier.LOG.error("Bad wake log {}: {}", file, ex.getMessage());
            }
        });
    }
}
