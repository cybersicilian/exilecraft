package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.Spread.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.client.GuideIndex.Entry;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen.Spread;
import com.cybersicilian.exile_core.ui.client.dusk.Glossary;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Named destinations only. Never interpret a mod's text as a command, URL or screen. */
final class GuideReferences {
    static final ResourceLocation PONDER = ResourceLocation.parse("create:ponder");
    static final ResourceLocation INDEX = ResourceLocation.parse("exile_core:guide_index");
    private static final List<Spread> PAGES = List.of(BESTIARY, HERBARIUM, LAPIDARY, FISHING, LIBRARY, CATALOGUE,
            SKILLS, MULTIBLOCKS, PROCESSES, PLAN, TREE, PLACES, BREWS, RESEARCH, KEYS, MEALS);

    private final LedgerScreen ledger;
    private final List<Entry> books;
    private final Consumer<Entry> open;

    GuideReferences(LedgerScreen ledger, List<Entry> books, Consumer<Entry> open) {
        this.ledger = ledger;
        this.books = books;
        this.open = open;
    }

    Entry index() {
        return new Entry(INDEX, GuideIndex.Topic.OTHER, tr("guides.index"), "Exilecraft", b -> {
            for (Entry book : books) {
                b.begin("guide/" + book.id(), book.title().getString());
                b.add(book.topic().label().getString() + " · " + book.mod());
            }
            for (Spread page : PAGES) {
                if (!ledger.shown(page)) continue;
                b.begin("journal/" + page, LedgerScreen.label(page).getString());
                b.add(tr("guides.term." + page.name().toLowerCase(Locale.ROOT)).getString());
            }
            Glossary.forEachTerm((id, title, definition) -> {
                b.begin("term/" + id, title);
                b.add(definition);
            });
            b.end();
            b.sections.sort(GuideBook.ALPHABETICAL);
        });
    }

    private static List<Spread> destinations(Entry book) {
        return switch (book.id().getNamespace()) {
            case "tide", "betterfishtanks" -> List.of(FISHING, BESTIARY);
            case "alexsmobs", "monsterexpansion", "wildernature", "complicated_bees" -> List.of(BESTIARY, PLACES);
            case "alexscaves" -> List.of(PLACES, LAPIDARY);
            case "punchy_moves", "parcool" -> List.of(KEYS, SKILLS);
            case "dynamictrees", "mysticalagriculture" -> List.of(HERBARIUM, PROCESSES);
            case "twilightdelight" -> List.of(MEALS, HERBARIUM);
            case "tconstruct" -> List.of(PROCESSES, LAPIDARY);
            case "apotheosis" -> List.of(TREE, SKILLS);
            case "exile_core" -> book.id().getPath().equals("bug_bible") ? List.of(BESTIARY, FISHING) : List.of(SKILLS, PROCESSES);
            default -> switch (book.topic()) {
                case TOOLS, MACHINES, BASICS -> List.of(MULTIBLOCKS, PROCESSES);
                case MAGIC -> List.of(BREWS, RESEARCH, SKILLS);
                case ADVENTURE -> List.of(PLACES, TREE);
                case NATURE -> List.of(BESTIARY, HERBARIUM);
                case OTHER -> List.of(LIBRARY, CATALOGUE);
            };
        };
    }

    record Link(Component label, Runnable action) {}

    private JsonObject bindings;
    private GuideLessons lessons;

    List<Link> lessons(Entry book, GuideBook.Section section) {
        if (book.id().equals(INDEX)) return List.of();
        if (book.id().equals(PONDER))
            return List.of(new Link(Component.literal(section.title()), () -> play(section)));
        if (bindings == null) {
            bindings = new JsonObject();
            try {
                if (net.neoforged.fml.ModList.get().isLoaded("ponder")) {
                    lessons = ledger.sceneLibrary().lessons();
                    var files = new GuideSource().files("exile_core", "guide_lessons", ".json");
                    var data = GuideBook.parse(files.getOrDefault("chapters", "{}"));
                    if (data.isJsonObject()) bindings = data.getAsJsonObject();
                }
            } catch (RuntimeException | LinkageError unavailable) {
                ExileCore.LOGGER.warn("Could not index journal lessons", unavailable);
            }
        }
        if (lessons == null) return List.of();
        List<Link> links = new ArrayList<>();
        for (var target : lessons.resolve(bindings, book.id().toString(), section)) {
            if (target.station()) {
                ResourceLocation item = ResourceLocation.tryParse(target.id());
                if (item != null) BuiltInRegistries.ITEM.getOptional(item).ifPresent(i ->
                        links.add(new Link(i.getDescription(), () -> ledger.watch(LedgerFilm.Request.demonstration(item)))));
            } else {
                var title = Component.translatable(target.id() + ".header");
                links.add(new Link(title, () -> ledger.watch(LedgerFilm.Request.chapter(target.id()))));
            }
        }
        return links;
    }

    private List<Link> links(LedgerCtx c, Entry book, GuideBook.Section section, String creature) {
        if (book.id().equals(INDEX)) {
            if (section.id().startsWith("guide/")) return books.stream()
                    .filter(e -> section.id().equals("guide/" + e.id()))
                    .map(e -> new Link(tr("guides.read"), () -> open.accept(e))).toList();
            if (section.id().startsWith("journal/")) return PAGES.stream()
                    .filter(s -> section.id().equals("journal/" + s) && ledger.shown(s)).map(this::page).toList();
            String[] key = section.id().split("\\.", 3);
            if (key.length < 2) return List.of();
            return books.stream().filter(e -> e.id().getNamespace().equals(key[1])).limit(2)
                    .map(e -> new Link(e.title(), () -> open.accept(e))).toList();
        }
        if (creature != null && c.view().bestiary().pages().stream().anyMatch(p -> p.entity().equals(creature)))
            return List.of(new Link(LedgerScreen.label(BESTIARY), () -> ledger.toBestiary(creature)));
        return destinations(book).stream().filter(ledger::shown).limit(2).map(this::page).toList();
    }

    private Link page(Spread s) {
        return new Link(LedgerScreen.label(s), () -> ledger.turnTo(s, null));
    }

    int draw(LedgerCtx c, Entry book, GuideBook.Section section, String creature, int y) {
        if (book.id().equals(PONDER)) {
            Component watch = tr("guides.scene.watch");
            c.text(watch, c.rx(), y, LedgerScreen.RED_INK);
            c.hot().add(c.rx(), y - 1, c.font().width(watch), 11, () -> play(section), List.of(watch));
            y += 13;
        }
        List<Link> links = links(c, book, section, creature);
        if (links.isEmpty()) return y;
        int space = w() / links.size(), x = c.rx();
        for (Link link : links) {
            String text = GuidesPage.fit(c, "→ " + link.label().getString(), space - 3);
            c.text(Component.literal(text), x, y, LedgerScreen.RED_INK);
            Runnable follow = book.id().equals(INDEX) && !section.id().startsWith("journal/")
                    ? link.action() : () -> ledger.followGuide(link.action());
            c.hot().add(x, y - 1, space - 2, 11, follow, List.of(link.label()));
            x += space;
        }
        c.g().fill(c.rx(), y + 10, c.rx() + w(), y + 11, LedgerScreen.PAPER_EDGE);
        return y + 15;
    }

    private void play(GuideBook.Section section) {
        ledger.watch(LedgerFilm.Request.chapter(section.id()));
    }

    void recipe(LedgerCtx c, net.minecraft.world.item.ItemStack stack, int x, int y) {
        Runnable making = LedgerRecipes.making(stack);
        if (making != null) c.hot().add(x, y, 16, 16, () -> ledger.followGuide(making),
                List.of(stack.getHoverName(), LedgerRecipes.makingTip()));
    }
}
