package com.cybersicilian.exile_core.ledger;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** The discovered books sent with the Ledger; definitions are resolved on the server. */
public final class LibraryPage {
    /** entity: the creature it is about, or "". */
    public record Book(String id, String kind, String title, String author, int act, String entity,
                       String dimension, int x, int y, int z) {}

    private LibraryPage() {}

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
