package com.cybersicilian.exile_core.lore;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.story.facts.SiteTexts;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Data-pack books and each player's durable, first-read library. */
public final class LoreBooks {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<Item> BOOK = ITEMS.register("lore_book", () -> new BookItem(new Item.Properties().stacksTo(1)));
    /** A folded note: a lore book of the {@code note} kind on one small sheet, read unfolding like a letter. */
    public static final Supplier<Item> NOTE = ITEMS.register("note", () -> new BookItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<AttachmentType<Library>> LIBRARY = ATTACHMENTS.register("library", () -> AttachmentType.serializable(Library::new).copyOnDeath().build());
    private static final Map<ResourceLocation, Definition> DEFINITIONS = new LinkedHashMap<>();
    /**
     * Other mods' lore items logged as books (a book file's {@code item}, #2647): Iron's Chronicle and its sealed books.
     * Picking one up or using it records the book in the Ledger's library; the mod's own screen still opens.
     */
    private static volatile Map<Item, ResourceLocation> itemBooks = Map.of();
    /** Books a world writes as it runs (Exile Legends' Founding Record), by the source that set them, beside the pack's. */
    private static final Map<String, Map<ResourceLocation, Definition>> WORLD = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<String> KINDS = Set.of("journal", "letter", "note", "field_notes", "treatise");
    private LoreBooks() {}

    public record Definition(ResourceLocation id, String kind, String title, String author, int act, List<String> text, Skill skill, ResourceLocation entity, String tongue) {}

    public static void init(IEventBus bus) {
        ITEMS.register(bus);
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(new Table()));
        NeoForge.EVENT_BUS.addListener(LoreBooks::readOnLectern);
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (e.getEntity() instanceof ServerPlayer player) logItemBook(player, e.getItemStack());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post e) -> {
            if (e.getPlayer() instanceof ServerPlayer player) logItemBook(player, e.getOriginalStack());
        });
    }

    /** Logs the book another mod's lore item stands for, without opening Core's screen over the mod's own. */
    private static void logItemBook(ServerPlayer player, ItemStack stack) {
        ResourceLocation key = stack.isEmpty() ? null : itemBooks.get(stack.getItem());
        Definition def = definition(key);
        if (def != null) record(player, key, def);
    }

    /** How near a placed lore book must lie to a ledger site to tell its account (matches {@code HistorySeats.NEAR}, #3278). */
    public static final int SITE_NEAR = 192;

    /** A lore book standing on a lectern (a structure's, #1546) is read where it stands, telling its ledger site's account (#3278). */
    private static void readOnLectern(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof LecternBlockEntity lectern) || !isLoreBook(lectern.getBook())) return;
        Optional<SiteAccount> account = resolveSite(lectern.getBook(), e.getLevel(), e.getPos().getX(), e.getPos().getZ());
        if (read(player, bookOf(lectern.getBook()), account)) { e.setCanceled(true); e.setCancellationResult(InteractionResult.SUCCESS); }
    }

    /** Nearest ledger site with an account within {@link #SITE_NEAR} blocks of {@code (x, z)}; empty when none (#3278). */
    public static Optional<RealmSites.Placed> siteAt(RealmSites sites, int x, int z) {
        return sites.sites().stream()
                .filter(p -> p.account().isPresent() && Math.hypot(p.at().x() - x, p.at().z() - z) <= SITE_NEAR)
                .min(Comparator.comparingDouble((RealmSites.Placed p) -> Math.hypot(p.at().x() - x, p.at().z() - z))
                        .thenComparingInt(p -> p.site().id().v()));
    }

    /** Looks up a ledger site's account by site id (#3278). */
    public static Optional<SiteAccount> accountById(RealmSites sites, int siteId) {
        return sites.sites().stream()
                .filter(p -> p.site().id().v() == siteId)
                .findFirst()
                .flatMap(RealmSites.Placed::account);
    }

    /** Returns {@code def} with {@code account}'s ledger pages appended so a book placed at a site tells its account (#3278). */
    public static Definition atSite(Definition def, SiteAccount account) {
        List<String> extra = SiteTexts.bookAccountPages(account);
        if (extra.isEmpty()) return def;
        List<String> combined = new ArrayList<>(def.text());
        combined.addAll(extra);
        return new Definition(def.id(), def.kind(), def.title(), def.author(), def.act(), List.copyOf(combined),
                def.skill(), def.entity(), def.tongue());
    }

    private static Optional<SiteAccount> resolveSite(ItemStack stack, Level level, int x, int z) {
        RealmSites sites = ExileServices.realmSites();
        OptionalInt tagged = siteOf(stack);
        if (tagged.isPresent()) return accountById(sites, tagged.getAsInt());
        if (level.dimension() != Level.OVERWORLD) return Optional.empty();
        return siteAt(sites, x, z).flatMap(RealmSites.Placed::account);
    }

    /**
     * Sets the books one source wrote for this world ({@code source} names it, "exile_legends:record"), replacing what it
     * set before; an empty list clears them. They read, log and reopen as the data-pack books do. Server thread.
     */
    public static void worldBooks(String source, java.util.Collection<Definition> books) {
        Map<ResourceLocation, Definition> byId = new LinkedHashMap<>();
        for (Definition d : books) if (KINDS.contains(d.kind()) && !d.text().isEmpty()) byId.put(d.id(), d);
        if (byId.isEmpty()) WORLD.remove(source);
        else WORLD.put(source, Map.copyOf(byId));
    }

    /** The pack's treatises whose act lies in {@code [from, to]} (#2926: a chest of a ring may hold one). */
    public static List<Definition> treatises(int from, int to) {
        List<Definition> out = new ArrayList<>();
        for (Definition d : DEFINITIONS.values())
            if (d.kind().equals("treatise") && d.act() >= from && d.act() <= to) out.add(d);
        return out;
    }

    /** A pack book by id, else a world's. */
    private static Definition definition(ResourceLocation key) {
        if (key == null) return null;
        Definition d = DEFINITIONS.get(key);
        if (d != null) return d;
        for (Map<ResourceLocation, Definition> books : WORLD.values()) if ((d = books.get(key)) != null) return d;
        return null;
    }

    /** A copy of a book to put in the world: a folded note for a letter or note, else a bound lore book. */
    public static ItemStack copy(Definition def) {
        boolean sheet = def.kind().equals("letter") || def.kind().equals("note");
        ItemStack stack = new ItemStack(sheet ? NOTE.get() : BOOK.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("book", def.id().toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    /** A copy of a book bound to a ledger site id so it always tells that site's account (#3278). */
    public static ItemStack copyAtSite(Definition def, int siteId) {
        ItemStack stack = copy(def);
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putInt("site", siteId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static boolean isLoreBook(ItemStack stack) { return stack.is(BOOK.get()) || stack.is(NOTE.get()); }

    /** The book id a lore book or note carries ({@code custom_data.book}). */
    private static String bookOf(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("book");
    }

    /** Explicit ledger site id bound on a lore book copy ({@code custom_data.site}), if any (#3278). */
    private static OptionalInt siteOf(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains("site") ? OptionalInt.of(tag.getInt("site")) : OptionalInt.empty();
    }

    private static final class Table extends SimpleJsonResourceReloadListener {
        Table() { super(new Gson(), "exile/books"); }
        @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<ResourceLocation, Definition> next = new LinkedHashMap<>();
            Map<Item, ResourceLocation> items = new java.util.HashMap<>();
            files.forEach((id, json) -> {
                try {
                    JsonObject o = json.getAsJsonObject();
                    String kind = o.get("kind").getAsString();
                    if (!KINDS.contains(kind)) throw new IllegalArgumentException("unknown kind " + kind);
                    Skill skill = kind.equals("treatise") ? Skill.require(o.get("skill").getAsString()) : null;
                    ResourceLocation entity = o.has("entity") ? ResourceLocation.parse(o.get("entity").getAsString()) : null;
                    List<String> text = new ArrayList<>();
                    o.getAsJsonArray("text").forEach(page -> text.add(page.getAsString()));
                    if (text.isEmpty() || text.size() > 60) throw new IllegalArgumentException("expected 1-60 pages");
                    next.put(id, new Definition(id, kind, o.get("title").getAsString(), o.get("author").getAsString(), o.get("act").getAsInt(), List.copyOf(text), skill, entity,
                            o.has("tongue") ? o.get("tongue").getAsString() : ""));
                    if (o.has("item")) {
                        ResourceLocation item = ResourceLocation.parse(o.get("item").getAsString());
                        if (net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(item))
                            items.put(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(item), id);
                    }
                } catch (RuntimeException ex) { ExileCore.LOGGER.error("Bad lore book {}: {}", id, ex.toString()); }
            });
            DEFINITIONS.clear(); DEFINITIONS.putAll(next);
            itemBooks = Map.copyOf(items);
        }
    }

    public static final class Library implements INBTSerializable<CompoundTag> {
        private CompoundTag entries = new CompoundTag();
        public boolean has(String id) { return entries.contains(id); }
        public boolean record(String id, ServerPlayer player) {
            return record(id, player, Optional.empty());
        }
        public boolean record(String id, ServerPlayer player, Optional<SiteAccount> site) {
            if (has(id)) return false;
            CompoundTag at = new CompoundTag();
            at.putString("dimension", player.level().dimension().location().toString());
            at.putInt("x", player.blockPosition().getX()); at.putInt("y", player.blockPosition().getY()); at.putInt("z", player.blockPosition().getZ());
            at.putLong("day", player.level().getDayTime() / 24000L);   // the same day the Ledger's places keep
            site.ifPresent(s -> at.putInt("site", s.site()));
            entries.put(id, at); return true;
        }
        OptionalInt siteOf(String id) {
            if (!has(id)) return OptionalInt.empty();
            CompoundTag at = entries.getCompound(id);
            return at.contains("site") ? OptionalInt.of(at.getInt("site")) : OptionalInt.empty();
        }
        /** A written book, kept whole: its title, author and pages with where it was first read. */
        boolean recordWritten(String id, ServerPlayer player, String title, String author, List<String> pages) {
            if (!record(id, player)) return false;
            CompoundTag at = entries.getCompound(id);
            at.putString("title", title); at.putString("author", author);
            ListTag text = new ListTag(); for (String page : pages) text.add(StringTag.valueOf(page)); at.put("text", text);
            return true;
        }
        @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) { return entries.copy(); }
        @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) { entries = tag.copy(); }
    }

    /** Reading a physical copy records the first location and applies its reward once. */
    public static boolean read(ServerPlayer player, String id) {
        return read(player, id, Optional.empty());
    }

    /** Reading a physical copy placed at a ledger site records that site and shows its account (#3278). */
    public static boolean read(ServerPlayer player, String id, Optional<SiteAccount> site) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        Definition def = definition(key);
        if (def == null) return false;
        record(player, key, def, site);
        show(player, site.map(a -> atSite(def, a)).orElse(def));
        site.ifPresent(a -> SITE_READERS.forEach(l -> l.accept(player, a.site())));
        return true;
    }

    /** Who hears that a book told a ledger site's account: the reader, and the site's id. */
    private static final List<java.util.function.BiConsumer<ServerPlayer, Integer>> SITE_READERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * Hears every read of a book that tells a ledger site's account (a copy bound to the site, or one opened near
     * it), each time it is read (#1660's lore-book hook: Legends tells the undertaking that turns on the place).
     */
    public static void onSiteRead(java.util.function.BiConsumer<ServerPlayer, Integer> listener) {
        SITE_READERS.add(listener);
    }

    /** Records a first read in the player's library and pays its reward once; true when it was new. */
    private static boolean record(ServerPlayer player, ResourceLocation key, Definition def) {
        return record(player, key, def, Optional.empty());
    }

    private static boolean record(ServerPlayer player, ResourceLocation key, Definition def, Optional<SiteAccount> site) {
        Library library = player.getData(LIBRARY);
        if (!library.record(key.toString(), player, site)) return false;
        if (def.skill() != null) ExileXp.grantLevel(player, def.skill());
        if (def.kind().equals("field_notes") && def.entity() != null) Bestiary.study(player, def.entity(), 1);
        if (def.kind().equals("journal") || def.kind().equals("letter") || def.kind().equals("note")) NicheActs.credit(player, History.READ_ACCOUNT, null, 0);
        Ledger.noted(player);
        return true;
    }

    /** Photographic Memory (Reading, #2140): a written book's library id starts so, then a hash of what it says. */
    public static final String WRITTEN = "written/";

    /** Photographic Memory: keeps a written book this player reads, so the Ledger's library can open it again. */
    public static void remember(ServerPlayer player, WrittenBookContent book) {
        String title = book.title().raw(), author = book.author();
        List<String> pages = book.pages().stream().map(page -> page.raw().getString()).toList();
        String id = WRITTEN + Integer.toHexString(Objects.hash(title, author, pages));
        if (player.getData(LIBRARY).recordWritten(id, player, title, author, pages)) Ledger.noted(player);
    }

    /** A remembered written book reopened from the Ledger, while the reader still has Photographic Memory. */
    private static boolean openWritten(ServerPlayer player, String id) {
        Library library = player.getData(LIBRARY);
        if (!library.has(id) || !com.cybersicilian.exile_core.skills.ExileSkills.has(player,
                com.cybersicilian.exile_core.reading.ReadingPerks.PHOTOGRAPHIC_MEMORY)) return false;
        CompoundTag e = library.entries.getCompound(id);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(e.getString("title"))); lines.add(Component.literal("by " + e.getString("author")));
        ListTag text = e.getList("text", Tag.TAG_STRING);
        for (int i = 0; i < text.size(); i++) lines.add(Component.literal(text.getString(i)));
        Words.read(player, lines);
        return true;
    }

    /** Reopening is restricted to books this player has actually read. */
    public static boolean open(ServerPlayer player, String id) {
        if (id.startsWith(WRITTEN)) return openWritten(player, id);
        ResourceLocation key = ResourceLocation.tryParse(id);
        Definition def = definition(key);
        Library library = player.getData(LIBRARY);
        if (def == null || !library.has(key.toString())) return false;
        OptionalInt siteId = library.siteOf(key.toString());
        Definition shown = siteId.isPresent()
                ? accountById(ExileServices.realmSites(), siteId.getAsInt()).map(a -> atSite(def, a)).orElse(def)
                : def;
        show(player, shown); return true;
    }
    private static void show(ServerPlayer player, Definition def) {
        if (def.kind().equals("letter") || def.kind().equals("note")) {   // a sheet: the writing alone, unfolding
            List<Component> body = new ArrayList<>();
            for (String page : def.text()) body.add(Component.literal(page));
            Words.read(player, body, Hearing.page(player, def.tongue(), def.id().toString()), 0, true);
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(def.title())); lines.add(Component.literal("by " + def.author()));
        for (String page : def.text()) lines.add(Component.literal(page));
        // a title and author read in any tongue; the pages are in their own (docs/languages.md)
        Words.read(player, lines, Hearing.page(player, def.tongue(), def.id().toString()), 2);
    }
    /**
     * Where each lore book this player has read was found, as a Ledger place of kind {@code book} (#45), so the Places
     * map and gazetteer mark it. Written books kept by Photographic Memory are left out: they were read, not found.
     */
    public static List<LedgerPlaces.Place> places(ServerPlayer player) {
        List<LedgerPlaces.Place> out = new ArrayList<>();
        Library library = player.getData(LIBRARY);
        for (String id : library.entries.getAllKeys()) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            Definition def = definition(key);
            if (def == null) continue;
            CompoundTag at = library.entries.getCompound(id);
            out.add(new LedgerPlaces.Place(def.title(), BOOK_PLACE, "", at.getInt("x"), at.getInt("y"), at.getInt("z"),
                    at.getLong("day"), 0, at.getString("dimension")));
        }
        return out;
    }

    /** The place kind a found book is filed under on the Ledger's Places page. */
    public static final String BOOK_PLACE = "book";

    public static ListTag writeLibrary(ServerPlayer player) {
        ListTag result = new ListTag();
        Library library = player.getData(LIBRARY);
        for (String id : library.entries.getAllKeys()) {
            if (id.startsWith(WRITTEN)) {   // a remembered written book: its own title and author, the pages left home
                CompoundTag row = library.entries.getCompound(id).copy();
                row.remove("text");
                row.putString("id", id); row.putString("kind", "written");
                result.add(row);
                continue;
            }
            ResourceLocation key = ResourceLocation.tryParse(id);
            Definition def = definition(key);
            if (def == null) continue;
            OptionalInt siteId = library.siteOf(id);
            Definition shown = siteId.isPresent()
                    ? accountById(ExileServices.realmSites(), siteId.getAsInt()).map(a -> atSite(def, a)).orElse(def)
                    : def;
            CompoundTag row = library.entries.getCompound(id).copy();
            row.putString("id", id); row.putString("kind", shown.kind()); row.putString("title", shown.title()); row.putString("author", shown.author()); row.putInt("act", shown.act());
            if (shown.entity() != null) row.putString("entity", shown.entity().toString());
            ListTag pages = new ListTag(); for (String page : shown.text()) pages.add(StringTag.valueOf(page)); row.put("text", pages);
            result.add(row);
        }
        return result;
    }
    private static final class BookItem extends Item {
        BookItem(Properties properties) { super(properties); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer server) {
                Optional<SiteAccount> account = resolveSite(stack, level, player.blockPosition().getX(), player.blockPosition().getZ());
                if (!read(server, bookOf(stack), account)) return InteractionResultHolder.fail(stack);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    }
}
