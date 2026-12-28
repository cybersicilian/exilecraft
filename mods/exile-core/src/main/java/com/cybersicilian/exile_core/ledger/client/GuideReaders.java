package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.google.gson.JsonObject;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Only installed providers supply content. No class names or actions are taken from book markup. */
final class GuideReaders {
    private GuideReaders() {}

    interface Open {
        void read(GuideBook book) throws ReflectiveOperationException;
    }

    interface Register {
        void add(ResourceLocation id, Component title, Open open);
    }

    private interface Probe {
        void run() throws ReflectiveOperationException;
    }

    private static void optional(String mod, Probe probe) {
        if (!ModList.get().isLoaded(mod)) return;
        try {
            probe.run();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            ExileCore.LOGGER.warn("Could not read {} guides", mod, ex);
        }
    }

    private static Object get(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }

    private static Object singleton(String type) throws ReflectiveOperationException {
        return Class.forName(type).getMethod("get").invoke(null);
    }

    static void discover(Register register) {
        optional("patchouli", () -> {
            var registry = Class.forName("vazkii.patchouli.common.book.BookRegistry");
            var books = (Map<?, ?>) registry.getField("books").get(registry.getField("INSTANCE").get(null));
            for (var entry : books.entrySet()) {
                if (!(entry.getKey() instanceof ResourceLocation id) || id.getNamespace().equals("patchouli")) continue;
                Object book = entry.getValue();
                String name = (String) book.getClass().getField("name").get(book);
                register.add(id, Component.translatable(name), b -> patchouli(b, book, name));
            }
        });
        optional("modonomicon", () -> {
            Object data = singleton("com.klikli_dev.modonomicon.data.BookDataManager");
            for (var entry : ((Map<?, ?>) get(data, "getBooks")).entrySet()) {
                if (!(entry.getKey() instanceof ResourceLocation id) || id.getNamespace().equals("modonomicon")) continue;
                Object book = entry.getValue();
                register.add(id, Component.translatable((String) get(book, "getName")), b -> modonomicon(b, data, book, id));
            }
        });
        optional("guideme", () -> {
            var guide = Class.forName("guideme.Guide");
            for (Object book : (Collection<?>) Class.forName("guideme.Guides").getMethod("getAll").invoke(null)) {
                ResourceLocation id = (ResourceLocation) guide.getMethod("getId").invoke(book);
                if (id.getNamespace().equals("guideme")) continue;
                Component title = Component.translatableWithFallback("item." + id.toLanguageKey(), GuideBook.label(id.getPath()));
                register.add(id, title, b -> {
                    String ns = (String) guide.getMethod("getDefaultNamespace").invoke(book);
                    String root = (String) guide.getMethod("getContentRootFolder").invoke(book);
                    GuideFiles.markdown(b, b.source.files(ns, root, ".md"));
                });
            }
        });
    }

    private static void patchouli(GuideBook b, Object book, String name) throws ReflectiveOperationException {
        Object contents = get(book, "getContents");
        var field = contents.getClass().getField("entries");
        if (((Map<?, ?>) field.get(contents)).isEmpty()) {
            book.getClass().getMethod("reloadContents", Level.class, boolean.class)
                    .invoke(book, Minecraft.getInstance().level, false);
            contents = get(book, "getContents");
        }
        book.getClass().getMethod("reloadLocks", boolean.class).invoke(book, false);
        b.begin("landing", name);
        b.add((String) book.getClass().getField("landingText").get(book));
        b.end();
        var source = Class.forName("vazkii.patchouli.client.book.BookPage").getField("sourceObject");
        // Patchouli orders categories and their entries by priority, reading state, sort number and title.
        var groups = new java.util.HashMap<Object, List<Object>>();
        for (Object entry : ((Map<?, ?>) field.get(contents)).values()) {
            if ((boolean) get(entry, "isLocked")) continue;
            Object category = get(entry, "getCategory");
            if (category != null && !(boolean) get(category, "isLocked"))
                groups.computeIfAbsent(category, k -> new java.util.ArrayList<>()).add(entry);
        }
        Object[] categories = groups.keySet().toArray();
        java.util.Arrays.sort(categories);
        for (Object category : categories) {
            Object[] entries = groups.get(category).toArray();
            java.util.Arrays.sort(entries);
            for (Object entry : entries) {
                ResourceLocation id = (ResourceLocation) get(entry, "getId");
                b.begin(id.getPath(), ((Component) get(entry, "getName")).getString());
                for (Object page : (List<?>) get(entry, "getPages")) {
                    if (source.get(page) instanceof JsonObject json) b.page(json);
                }
            }
        }
    }

    private static void modonomicon(GuideBook b, Object data, Object book, ResourceLocation id) throws ReflectiveOperationException {
        Minecraft mc = Minecraft.getInstance();
        if (!(boolean) get(data, "areBooksBuilt"))
            data.getClass().getMethod("tryBuildBooks", Level.class).invoke(data, mc.level);
        Object state = singleton("com.klikli_dev.modonomicon.bookstate.BookUnlockStateManager");
        var type = Class.forName("com.klikli_dev.modonomicon.book.entries.BookEntry");
        var category = Class.forName("com.klikli_dev.modonomicon.book.BookCategory");
        var visible = state.getClass().getMethod("isUnlockedFor", Player.class, type);
        var unlocked = state.getClass().getMethod("isUnlockedFor", Player.class, category);
        var read = state.getClass().getMethod("isReadFor", Player.class, type);
        var content = Class.forName("com.klikli_dev.modonomicon.book.entries.BookContentEntry");
        var pages = type.getMethod("getUnlockedPagesFor", Player.class);
        b.begin("landing", (String) get(book, "getName"));
        Object description = get(book, "getDescription");
        if (description != null) b.add((String) get(description, "getString"));
        b.end();
        int start = b.sections.size();
        var categoryOrder = new java.util.HashMap<String, Integer>();
        var entryOrder = new java.util.HashMap<String, Integer>();
        for (Object entry : ((Map<?, ?>) get(book, "getEntries")).values()) {
            if (!content.isInstance(entry)) continue;
            if (!(boolean) visible.invoke(state, mc.player, entry)
                    || !(boolean) unlocked.invoke(state, mc.player, get(entry, "getCategory"))) continue;
            ResourceLocation key = (ResourceLocation) get(entry, "getId");
            categoryOrder.put(key.getPath(), (int) get(get(entry, "getCategory"), "getSortNumber"));
            entryOrder.put(key.getPath(), (int) get(entry, "getSortNumber"));
            b.begin(key.getPath(), (String) get(entry, "getName"));
            b.add((String) get(entry, "getDescription"));
            for (Object page : (List<?>) pages.invoke(entry, mc.player)) {
                for (String method : List.of("getTitle", "getTitle1", "getTitle2", "getText", "getRecipeId1", "getRecipeId2")) {
                    try {
                        Object part = get(page, method);
                        if (part instanceof ResourceLocation recipe) b.add(b.source.recipe(recipe.toString()));
                        else if (part instanceof String s) b.add(s);
                        else if (part != null) b.add((String) get(part, "getString"));
                    } catch (NoSuchMethodException ignored) { /* Each page type exposes different fields. */ }
                }
            }
            if (!(boolean) read.invoke(state, mc.player, entry)) {
                b.onRead.put(key.getPath(), () -> optional("modonomicon", () -> notifyRead(id, key)));
            }
        }
        b.end();
        b.sections.subList(start, b.sections.size()).sort(Comparator
                .comparingInt((GuideBook.Section s) -> s.id().endsWith("getting_started") ? -1 : categoryOrder.get(s.id()))
                .thenComparingInt(s -> entryOrder.get(s.id())).thenComparing(GuideBook.ALPHABETICAL));
    }

    // Preserve entry prerequisites. Only viewing an unlocked chapter sends the provider's read receipt.
    private static void notifyRead(ResourceLocation book, ResourceLocation entry) throws ReflectiveOperationException {
        Object network = Class.forName("com.klikli_dev.modonomicon.platform.Services").getField("NETWORK").get(null);
        Object message = Class.forName("com.klikli_dev.modonomicon.networking.BookEntryReadMessage")
                .getConstructor(ResourceLocation.class, ResourceLocation.class).newInstance(book, entry);
        Class.forName("com.klikli_dev.modonomicon.platform.services.NetworkHelper")
                .getMethod("sendToServer", Class.forName("com.klikli_dev.modonomicon.networking.Message"))
                .invoke(network, message);
    }

    static void voltaic(GuideBook b) {
        optional("electrodynamics", () -> module(b, "electrodynamics.client.guidebook.ModuleElectrodynamics"));
        optional("nuclearscience", () -> module(b, "nuclearscience.client.guidebook.ModuleNuclearScience"));
    }

    private static void module(GuideBook b, String name) throws ReflectiveOperationException {
        Object module = Class.forName(name).getConstructor().newInstance();
        get(module, "addChapters");
        var type = Class.forName("voltaic.client.guidebook.utils.pagedata.text.TextWrapperObject");
        var text = type.getField("text");
        int i = 0;
        for (Object chapter : (List<?>) module.getClass().getField("chapters").get(module)) {
            b.begin(name + ++i, ((Component) get(chapter, "getTitle")).getString());
            for (Object part : (List<?>) chapter.getClass().getField("pageData").get(chapter)) {
                if (type.isInstance(part) && text.get(part) instanceof Component c) b.add(c.getString());
            }
        }
    }

    static void fishing(GuideBook b) {
        FishingPage page = FishingPage.latest;
        b.begin("waters", tr("fishing.waters").getString());
        if (page.caught().isEmpty()) b.add(tr("fishing.none").getString());
        for (var water : page.waters()) {
            String state = water.open() ? tr("fishing.open").getString() : Integer.toString(water.level());
            b.add(tr("fishing.water." + water.water()).getString() + " · " + state);
        }
        for (var fish : page.caught()) {
            String key = fish.item().replace(':', '.');
            b.begin(fish.item(), b.named("item." + key));
            if (!fish.page().isEmpty()) b.creatures.put(fish.item(), fish.page());
            b.item(fish.item());
            b.add(b.source.language().get("journal.description." + key));
            b.add(tr("fishing.water." + fish.water()).getString());
            if (fish.best() > 0) b.add(tr("fishing.best").getString() + " · " + FishGallery.length(fish.best()));
            if (fish.record() > 0) b.add(tr("fishing.record", FishGallery.length(fish.record())).getString());
            if (!fish.hours().isEmpty()) b.add(tr("fishing.hours", fish.hours()).getString());
            if (!fish.weather().isEmpty()) b.add(tr("fishing.weather", FishGallery.named(fish.weather(), "fishing.sky.")).getString());
            if (!fish.moon().isEmpty()) b.add(tr("fishing.moon", FishGallery.named(fish.moon(), "fishing.phase.")).getString());
        }
    }
}
