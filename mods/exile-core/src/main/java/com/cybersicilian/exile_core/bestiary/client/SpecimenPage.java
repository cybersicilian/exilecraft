package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Kinship;
import com.cybersicilian.exile.rules.bestiary.Specimen;
import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile.rules.bestiary.Specimen.Kind;
import com.cybersicilian.exile_core.bestiary.SpecimenView;
import com.cybersicilian.exile_core.bestiary.SpecimenView.Page;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Links;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import com.cybersicilian.exile_core.ledger.client.LedgerRecipes;
import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * The Herbarium and Lapidary spreads of the Ledger (docs/bestiary.md, "The Herbarium and the Lapidary"), in the Bestiary's
 * own form: the list of what you have studied on the left, and on the right one page, with its bar of unlocks, its sketch
 * ({@link SpecimenScene}) with its parts pointed out ({@link SpecimenNotes}), its lineage, its other forms, a mineral's
 * hardness on the Mohs scale, where it is found, its items, its habit, what it is good for ({@link SpecimenUses}) and its
 * account. What is not learned yet is an empty frame with the bar that fills it.
 */
public final class SpecimenPage {
    private static final int LIST = BestiaryPage.LIST, GUTTER = 16, ROW = 13, GAP = 4, STRIP_H = 54, WORDS_H = 40, PLATE_MOST = 240, BESIDE = 4;
    private static final StudyInk STUDY = new StudyInk("cabinet");
    private static final Map<Kind, ItemLike> KINDS = new EnumMap<>(Map.ofEntries(
            Map.entry(Kind.TREE, Items.OAK_SAPLING), Map.entry(Kind.SHRUB, Items.SWEET_BERRIES), Map.entry(Kind.FLOWER, Items.POPPY),
            Map.entry(Kind.CROP, Items.WHEAT), Map.entry(Kind.WILD, Items.FERN), Map.entry(Kind.FUNGUS, Items.RED_MUSHROOM),
            Map.entry(Kind.WATER, Items.KELP), Map.entry(Kind.GEM, Items.AMETHYST_SHARD), Map.entry(Kind.ORE, Items.IRON_ORE),
            Map.entry(Kind.MINERAL, Items.QUARTZ), Map.entry(Kind.ROCK, Items.GRANITE)));

    public final ListSearch<Page> search = new ListSearch<>(SpecimenPage::words);
    private final Book book;
    private final LockedNames locked = new LockedNames();
    private String selected, sceneOf = "";
    private SpecimenView sorted;
    private List<Page> pages = List.of();
    private Page kinOf;
    private List<StudyInk.Kin> kin = List.of();
    private SpecimenScene plate;
    private List<SpecimenScene> forms = List.of();
    private final SpecimenPlates plates = new SpecimenPlates();
    private final SpecimenNotes notes = new SpecimenNotes();
    private final SpecimenUses uses = new SpecimenUses();

    public SpecimenPage(Book book) { this.book = book; }

    /** Draws the spread between {@code lx} and {@code x1}. */
    public void draw(GuiGraphics g, Font font, SpecimenView view, int lx, int x1, int top, int bottom, Hot hot, Links links) {
        int total = view.total(book);
        if (sorted != view) {
            sorted = view;
            kinOf = null;
            pages = view.pages(book).stream().sorted(Comparator.comparing((Page p) -> name(p).getString(), String.CASE_INSENSITIVE_ORDER)).toList();
        }
        LedgerInk.text(g, font, tr("tab." + book.id()), lx, top, INK);
        LedgerInk.right(g, font, pages.size() + "/" + total, lx + LIST, top, FADED);
        LedgerInk.bar(g, lx, top + 11, LIST, 4, total == 0 ? 0 : pages.size() / (float) total, GOLD);
        int y = search.draw(g, font, lx, top + 20, LIST, pages, filters(), hot);
        List<Page> kept = search.kept();
        if (kept.isEmpty()) {
            boolean found = locked.matches(search.typed(), view.locked().getOrDefault(book, List.of()),
                    id -> Component.translatable("exile_cabinet.name." + id));
            Component hint = found ? tr("cabinet.locked", search.typed().strip())
                    : search.active() ? tr("nature.no_match") : tr("cabinet.empty." + book.id());
            LedgerInk.wrap(g, font, hint, lx, y + 3, LIST, found ? INK : FADED);
            return;
        }
        Page open = kept.stream().filter(p -> p.id().equals(selected)).findFirst().orElse(kept.get(0));
        list(g, font, kept, search.active() ? 0 : total - pages.size(), open, lx, y, bottom, hot);
        page(g, font, open, lx + LIST + GUTTER, x1, top, bottom, hot, links);
    }

    private List<Filter<Page>> filters() {
        List<Filter<Page>> out = new ArrayList<>();
        KINDS.forEach((kind, icon) -> {
            if (kind.book() == book) out.add(new Filter<>("kind", kind.id(), icon, kind(kind), p -> p.kind() == kind));
        });
        out.add(new Filter<>("progress", "open", Items.WRITABLE_BOOK, tr("bestiary.open"), p -> !p.track().complete()));
        out.add(new Filter<>("progress", "complete", Items.WRITTEN_BOOK, tr("bestiary.complete"), p -> p.track().complete()));
        return out;
    }

    /** What a page is found by: everything on it that is learned. */
    private static String words(Page p) {
        StringBuilder out = new StringBuilder(name(p).getString()).append(' ').append(kind(p.kind()).getString()).append(' ').append(p.latin());
        p.lineage().forEach(rank -> out.append(' ').append(rank));
        if (p.shows(Field.HABITAT)) out.append(' ').append(Component.translatable(line("found", p)).getString());
        p.parts().forEach(i -> out.append(' ').append(stack(i).getHoverName().getString()));
        return out.toString();
    }

    /** What is studied, each over its bar to the next unlock; then a locked row for each of {@code unstudied}. */
    private void list(GuiGraphics g, Font font, List<Page> kept, int unstudied, Page open, int x, int y, int bottom, Hot hot) {
        int total = kept.size() + unstudied, rows = Math.max(1, (bottom - 12 - y) / ROW), from = search.scroll().from(total, rows, x, y, LIST, bottom - y);
        for (int i = from; i < Math.min(total, from + rows); i++, y += ROW) {
            if (i >= kept.size()) {
                LedgerInk.text(g, font, Component.literal("???"), x, y, FADED);
                continue;
            }
            Page p = kept.get(i);
            LedgerInk.text(g, font, Component.literal(font.plainSubstrByWidth(name(p).getString(), LIST)), x, y, p == open ? GOLD : INK);
            LedgerInk.bar(g, x, y + 9, LIST, 3, (float) p.track().nextFilled(), p.track().complete() ? GOLD : RESONANT);
            hot.add(x, y - 1, LIST, ROW, () -> selected = p.id(), p.track().next().map(u -> STUDY.tip(p.track(), u)).orElse(null));
        }
        search.scroll().arrows(g, font, x, bottom - 9, rows, hot);
    }

    private void page(GuiGraphics g, Font font, Page p, int x, int x1, int top, int bottom, Hot hot, Links links) {
        if (!p.id().equals(sceneOf)) {
            sceneOf = p.id();
            plate = SpecimenScene.plate(p).orElse(null);
            forms = SpecimenScene.forms(p);
        }
        int w = x1 - x, half = (w - 10) / 2;
        plates.wash(PlateInk.wash(p.track()));   // the sketch washed in watercolour as far as the specimen is studied
        title(g, font, p, x, x1, top);
        if (book == Book.HERBARIUM) {
            var herb = com.cybersicilian.exile_core.body.HerbalPlants.page(p.look());
            if (herb != null) {
                g.renderItem(new ItemStack(com.cybersicilian.exile_core.body.BodyInit.BANDAGE.get()), x1 - 16, top + 9);
                hot.add(x1 - 16, top + 9, 16, 16, null,
                        com.cybersicilian.exile_core.body.RemedyItem.notes(herb, p.track().studies()));
            }
        }
        STUDY.track(g, font, p.track(), x, top + 28, w, hot);

        List<FormattedCharSequence> habits = lines(font, p, Field.BEHAVIOUR, "habits", half), account = lines(font, p, Field.LORE, "account", half);
        // the plate takes what the words leave
        int under = (p.shows(Field.BEHAVIOUR) ? habits.size() * font.lineHeight : WORDS_H) + 2, words = Math.max(under + 18 + font.lineHeight, account.size() * font.lineHeight);
        int y = top + 49, plateH = Math.max(96, Math.min(PLATE_MOST, bottom - y - STRIP_H - 2 * GAP - 2 - words));
        boolean hard = p.track().unlock(Field.SIZE).isPresent();
        int a = (w - GAP) * 66 / 100, cx = x + a + GAP, foot = y + plateH + GAP, strip = w * 34 / 100, bx = x + strip + GAP, b = hard ? w * 20 / 100 : 0, fx = bx + (hard ? b + GAP : 0);

        boolean noted = p.shows(Field.POSES) && plate != null && notes.any(path(p));
        int figureW = noted ? a * 44 / 100 : a - 8;
        if (frame(g, font, p, Field.SKETCH, x, y, a, plateH, hot, true) && plate != null) plates.stand(plate, x + (a - figureW) / 2, y + 2, figureW, plateH - 4);
        if (frame(g, font, p, Field.TAXON, cx, y, x1 - cx, plateH, hot, true)) {
            StudyInk.lineage(g, font, p.lineage(), book == Book.HERBARIUM ? 2 : 0, kin(p), cx, y, x1 - cx, plateH, hot);
        }
        if (frame(g, font, p, Field.POSES, x, foot, strip, STRIP_H, hot, true) && !forms.isEmpty()) {
            int n = Math.min(forms.size(), Math.max(1, strip / 34)), each = (strip - 4) / n;
            for (int i = 0; i < n; i++) plates.stand(forms.get(i), x + 2 + i * each, foot + 2, each, STRIP_H - 4);
        }
        plates.ink(g, x, y, w, plateH + GAP + STRIP_H);
        if (noted) notes.draw(g, font, path(p), plate, x, y + 2, a, plateH - 4, figureW);
        if (hard && frame(g, font, p, Field.SIZE, bx, foot, b, STRIP_H, hot, true)) hardness(g, font, p.hardness(), bx, foot, b, hot);

        found(g, font, p, fx, foot, x1, hot);
        parts(g, p, fx, foot + 25, x1, hot);

        int ty = foot + STRIP_H + GAP + 2, rx = x + half + 10;
        if (frame(g, font, p, Field.BEHAVIOUR, x, ty, half, WORDS_H, hot, false)) text(g, font, habits, x, ty);
        uses.row(g, p, links, x, ty + under, x + half, hot);
        StudyInk.beside(g, font, tr("cabinet.beside"), beside(p), x, ty + under + 19, x + half, hot);
        if (frame(g, font, p, Field.LORE, rx, ty, half, WORDS_H, hot, false)) text(g, font, account, rx, ty);
    }

    /** The name, its scientific name or formula under it, and its kind on the right. */
    private void title(GuiGraphics g, Font font, Page p, int x, int x1, int top) {
        g.pose().pushPose();
        g.pose().translate(x, top, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, name(p), 0, 0, INK, false);
        g.pose().popPose();
        LedgerInk.text(g, font, Component.literal(p.latin()).withStyle(s -> s.withItalic(book == Book.HERBARIUM)), x, top + 13, FADED);
        LedgerInk.right(g, font, kind(p.kind()).getString(), x1, top + 1, FADED);
        g.fill(x, top + 23, x1, top + 24, PAPER_EDGE);
    }

    private static boolean frame(GuiGraphics g, Font font, Page p, Field f, int x, int y, int w, int h, Hot hot, boolean always) {
        return STUDY.frame(g, font, p.track(), p.shows(f), f, x, y, w, h, hot, always);
    }

    /** The Mohs scale from talc to diamond, a mark where this stands, and on hover what it scratches. */
    private static void hardness(GuiGraphics g, Font font, double hardness, int x, int y, int w, Hot hot) {
        int x0 = x + 8, span = w - 17, rule = y + 30;
        g.hLine(x0, x0 + span, rule, FADED);
        for (int n = 1; n <= Specimen.HARDEST; n++) g.vLine(scale(x0, span, n), rule - (n == 1 || n % 5 == 0 ? 6 : 4), rule, FADED);
        int at = scale(x0, span, hardness);
        for (int i = 0; i < 4; i++) g.hLine(at - i, at + i, rule + 2 + i, RED_INK);
        g.vLine(at, rule - 8, rule + 1, RED_INK);
        Component caption = tr("cabinet.hardness", hardness == Math.rint(hardness) ? Integer.toString((int) hardness) : String.format(Locale.ROOT, "%.1f", hardness));
        LedgerInk.text(g, font, caption, x + (w - font.width(caption)) / 2, y + STRIP_H - 13, INK);
        int below = (int) Math.ceil(hardness) - 1;
        hot.add(x, y, w, STRIP_H, null, List.of(below < 1 ? tr("cabinet.softest") : tr("cabinet.scratches", tr("cabinet.mohs." + below))));
    }

    private static int scale(int x0, int span, double hardness) { return x0 + (int) Math.round((hardness - 1) / (Specimen.HARDEST - 1) * span); }

    private static void found(GuiGraphics g, Font font, Page p, int x, int y, int x1, Hot hot) {
        if (!frame(g, font, p, Field.HABITAT, x, y, x1 - x, 24, hot, false)) return;
        Component place = Component.translatable(line("found", p));
        List<FormattedCharSequence> lines = font.split(place, x1 - x);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), x, y + (lines.size() == 1 ? 6 : 1) + i * 9, INK, false);
        hot.add(x, y, x1 - x, 22, null, lines.size() > 2 ? List.of(place) : List.of(STUDY.field(Field.HABITAT)));
    }

    /** Each of its items; a click shows what it is used for. */
    private static void parts(GuiGraphics g, Page p, int x, int y, int x1, Hot hot) {
        if (!frame(g, Minecraft.getInstance().font, p, Field.DROPS, x, y, x1 - x, STRIP_H - 25, hot, false)) return;
        for (String id : p.parts()) {
            if (x + 18 > x1) return;
            ItemStack stack = stack(id);
            g.renderItem(stack, x + 1, y + 4);
            List<Component> tip = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
            tip.add(tr("bestiary.uses").withStyle(ChatFormatting.DARK_GRAY));
            hot.add(x, y + 3, 18, 18, () -> LedgerRecipes.show(ItemThing.of(stack), Look.USING), tip);
            x += 20;
        }
    }

    /**
     * The other studied pages nearest by lineage: its genus, then its family and its order; its class only when nothing
     * stands nearer. Found once for a page, not every frame.
     */
    private List<StudyInk.Kin> kin(Page p) {
        if (p.equals(kinOf)) return kin;
        kinOf = p;
        Map<Page, Integer> near = new HashMap<>();
        for (Page o : pages) if (o != p) near.put(o, Kinship.shared(p.lineage(), o.lineage()));
        int least = near.values().stream().anyMatch(n -> n >= ORDER) ? ORDER : ORDER - 1;
        return kin = near.entrySet().stream().filter(e -> e.getValue() >= least)
                .sorted(Map.Entry.<Page, Integer>comparingByValue().reversed().thenComparing(e -> name(e.getKey()).getString())).limit(KIN)
                .map(e -> new StudyInk.Kin(name(e.getKey()), () -> visit(e.getKey()), p.lineage().get(e.getValue() - 1))).toList();
    }

    private StudyInk.Kin link(Page o) { return new StudyInk.Kin(name(o), () -> visit(o)); }

    private void visit(Page other) {
        if (!search.kept().contains(other)) search.find("");
        selected = other.id();
    }

    /** The studied pages that share most of its grounds. */
    private List<StudyInk.Kin> beside(Page p) {
        if (!p.shows(Field.HABITAT)) return List.of();
        Set<String> here = grounds(p);
        return pages.stream().filter(o -> o != p && o.shows(Field.HABITAT) && shared(here, o) > 0)
                .sorted(Comparator.comparingDouble((Page o) -> -shared(here, o) / (double) (here.size() + grounds(o).size()))).limit(BESIDE).map(this::link).toList();
    }

    private static long shared(Set<String> here, Page o) { return grounds(o).stream().filter(here::contains).count(); }

    private static Set<String> grounds(Page p) {
        Set<String> out = new HashSet<>();
        for (String place : Component.translatable(line("found", p)).getString().toLowerCase(Locale.ROOT).split("[,;]")) out.add(place.trim());
        return out;
    }

    private static List<FormattedCharSequence> lines(Font font, Page p, Field f, String key, int w) {
        return p.shows(f) && Language.getInstance().has(line(key, p)) ? font.split(Component.translatable(line(key, p)), w) : List.of();
    }

    private static void text(GuiGraphics g, Font font, List<FormattedCharSequence> lines, int x, int y) {
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + i * font.lineHeight, INK, false);
    }

    private static ItemStack stack(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))); }

    /** Ranks two plants of one order share, and the most kin a page names. */
    private static final int ORDER = 3, KIN = 12;

    private static String path(Page p) { return ResourceLocation.parse(p.id()).getPath(); }

    /** The key of one of a page's own lines (gen_cabinet.py). */
    static String line(String key, Page p) { return "exile_cabinet." + key + "." + path(p); }

    private static Component name(Page p) { return Component.translatable(line("name", p)); }

    private static MutableComponent kind(Kind k) { return tr("cabinet.kind." + k.id()); }

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }
}
