package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.scene.Scenes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The discovered books sent with the Ledger; definitions are resolved on the server. Scenes the player has seen
 * stand here too (kind {@value #SCENE_KIND}, id {@value #SCENE} + the scene's id, title its card's lang key or ""),
 * and "reading" one watches it again (#1255).
 */
public final class LibraryPage {
    public static final String SCENE_KIND = "scene";
    public static final String SCENE = "scene:";

    /** entity: the creature it is about, or "". */
    public record Book(String id, String kind, String title, String author, int act, String entity,
                       String dimension, int x, int y, int z) {}

    private LibraryPage() {}

    /** The rows for the scenes this player has seen, in the same shape as the books. */
    public static ListTag writeScenes(ServerPlayer player) {
        ListTag rows = new ListTag();
        for (var seen : Scenes.seenScenes(player)) {
            CompoundTag row = new CompoundTag();
            row.putString("id", SCENE + seen.getKey());
            row.putString("kind", SCENE_KIND);
            row.putString("title", seen.getValue());
            rows.add(row);
        }
        return rows;
    }

    /** Watches a seen scene again when {@code id} names one; false when it names a book. */
    public static boolean watch(ServerPlayer player, String id) {
        if (!id.startsWith(SCENE)) return false;
        Scenes.replay(player, ResourceLocation.tryParse(id.substring(SCENE.length())));
        return true;
    }

    public static List<Book> read(ListTag tags) {
        List<Book> books = new ArrayList<>();
        for (int i = 0; i < tags.size(); i++) {
            CompoundTag t = tags.getCompound(i);
            books.add(new Book(t.getString("id"), t.getString("kind"), t.getString("title"),
                    t.getString("author"), t.getInt("act"), t.getString("entity"), t.getString("dimension"),
                    t.getInt("x"), t.getInt("y"), t.getInt("z")));
        }
        return List.copyOf(books);
    }
}
