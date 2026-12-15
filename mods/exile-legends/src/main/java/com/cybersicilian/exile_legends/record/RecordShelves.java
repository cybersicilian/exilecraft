package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile_core.lore.LoreBooks.Definition;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Founding Record's books in the world (#45). Exile Core reads them as lore books ({@link #install}: logged in the
 * Ledger's library and on its Places map when read), and each is put out at its home site once that site is bound and
 * a player comes near: on an empty lectern there, else into a chest or barrel the site was built with and nobody has
 * opened yet (it still holds its loot table). A site with neither keeps its books until it has one. Checked every five
 * seconds, and only while some book still waits for a bound site.
 */
public final class RecordShelves {
    /** Core's source name for these books. */
    static final String SOURCE = "exile_legends:record";
    private static final int CHECK_TICKS = 100;
    /** A player this near a site's spot brings its books out; the site's lectern or chest is looked for this near it. */
    private static final double SIGHT = 48;
    private static final int REACH = 12, REACH_Y = 8;

    /** A book still to put out: its Core definition and its home slot key ("survey_post:3"). */
    private record Waiting(Definition book, String home) {}

    private static final List<Waiting> WAITING = new ArrayList<>();

    private RecordShelves() {}

    /** Hands the Record's books to Exile Core and lists those still to put out. On server start and once written. */
    static void install(MinecraftServer server) {
        RecordData data = RecordData.get(server);
        List<Definition> books = new ArrayList<>();
        WAITING.clear();
        for (String json : data.books) {
            JsonObject o;
            try {
                o = JsonParser.parseString(json).getAsJsonObject();
            } catch (RuntimeException e) {
                ExileLegends.LOG.warn("A damaged Founding Record book: {}", e.toString());
                continue;
            }
            Definition d = definition(o);
            books.add(d);
            String home = o.has("home") ? o.get("home").getAsString() : null;
            if (home != null && !data.shelved.contains(d.id().toString())) WAITING.add(new Waiting(d, home));
        }
        com.cybersicilian.exile_core.lore.LoreBooks.worldBooks(SOURCE, books);
    }

    static void serverStopped() {
        WAITING.clear();
    }

    /** One Record book as Core's: its paragraphs are its pages, its kind Core's name for it. */
    static Definition definition(JsonObject o) {
        String kind = switch (o.get("kind").getAsString()) {
            case "letter" -> "letter";
            case "field_note", "field_notes" -> "field_notes";   // worlds written before the kinds matched Core's
            default -> "journal";
        };
        List<String> pages = new ArrayList<>();
        for (String p : o.get("text").getAsString().split("\n\n")) if (!p.isBlank() && pages.size() < 60) pages.add(p.trim());
        if (pages.isEmpty()) pages.add(o.get("title").getAsString());
        return new Definition(id(o.get("id").getAsString()), kind, o.get("title").getAsString(),
                o.get("author").getAsString(), o.get("act").getAsInt(), List.copyOf(pages), null, null,
                o.has("tongue") ? o.get("tongue").getAsString() : "");   // the Grove's tally is in Urun (#3462)
    }

    /** The book's id as a resource location: a family name the id can't hold becomes underscores. */
    static ResourceLocation id(String id) {
        ResourceLocation at = ResourceLocation.tryParse(id);
        if (at != null) return at;
        String path = id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        return ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, path);
    }

    static void serverTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (WAITING.isEmpty() || server.getTickCount() % CHECK_TICKS != 40) return;
        RecordData data = RecordData.get(server);
        for (RecordData.Slot slot : data.slots) {
            if (!slot.bound() || WAITING.stream().noneMatch(w -> w.home().equals(slot.key()))) continue;
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(slot.dimension)));
            if (level == null || !level.hasNearbyAlivePlayer(slot.pos.getX() + 0.5, slot.pos.getY(), slot.pos.getZ() + 0.5, SIGHT)) continue;
            for (Iterator<Waiting> it = WAITING.iterator(); it.hasNext(); ) {
                Waiting w = it.next();
                if (!w.home().equals(slot.key()) || !shelve(level, slot.pos, w.book())) continue;
                data.shelved.add(w.book().id().toString());
                data.setDirty();
                it.remove();
            }
        }
    }

    /** Puts one book out near {@code at}: an empty lectern first, else an unopened site chest. False when neither. */
    private static boolean shelve(ServerLevel level, BlockPos at, Definition book) {
        ItemStack copy = com.cybersicilian.exile_core.lore.LoreBooks.copy(book);
        Optional<RandomizableContainerBlockEntity> chest = Optional.empty();
        for (BlockEntity be : near(level, at)) {
            if (be instanceof LecternBlockEntity lectern && !lectern.hasBook()
                    && LecternBlock.tryPlaceBook(null, level, be.getBlockPos(), be.getBlockState(), copy)) {
                return true;
            }
            if (chest.isEmpty() && be instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null) chest = Optional.of(c);
        }
        if (chest.isEmpty()) return false;
        RandomizableContainerBlockEntity c = chest.get();
        for (int i = 0; i < c.getContainerSize(); i++) {   // the first look rolls its loot, as opening it would
            if (!c.getItem(i).isEmpty()) continue;
            c.setItem(i, copy);
            c.setChanged();
            return true;
        }
        return false;
    }

    /** The block entities within reach of {@code at}, in chunks already loaded. */
    private static List<BlockEntity> near(ServerLevel level, BlockPos at) {
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = (at.getX() - REACH) >> 4; cx <= (at.getX() + REACH) >> 4; cx++) {
            for (int cz = (at.getZ() - REACH) >> 4; cz <= (at.getZ() + REACH) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (Math.abs(p.getX() - at.getX()) <= REACH && Math.abs(p.getZ() - at.getZ()) <= REACH
                            && Math.abs(p.getY() - at.getY()) <= REACH_Y) out.add(be);
                }
            }
        }
        return out;
    }
}
