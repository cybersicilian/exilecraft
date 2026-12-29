package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Drops.Drop;
import com.cybersicilian.exile.rules.bestiary.StudyTrack.Unlock;
import com.cybersicilian.exile.rules.bestiary.Taxon;
import com.cybersicilian.exile.rules.bestiary.Variants;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.cybersicilian.exile_core.bestiary.BestiaryView.Page;
import com.cybersicilian.exile_core.bestiary.BodyTrait;
import com.cybersicilian.exile_core.ledger.LibraryPage.Book;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import com.cybersicilian.exile_core.ledger.client.LedgerRecipes;
import com.cybersicilian.exile_core.ledger.client.ListFold;
import com.cybersicilian.exile_core.ledger.client.ListFold.Group;
import com.cybersicilian.exile_core.ledger.client.ListFold.Line;
import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.skills.Senses;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * The Bestiary spread of the Ledger (design bible: "Combat skills, the bestiary and the map"; docs/bestiary.md, "The
 * page"). A narrow list on the left holds the creatures you have studied, each with a bar to its next unlock, then a
 * locked row for each other creature this world can hold. The rest is the selected creature's page: a bar with one
 * segment for each unlock, the creature sketched ({@link BestiaryPlates}) with its anatomy pointed out
 * ({@link BestiaryAnatomy}) and what hurts it under it, its place in the Systema's tree, sketches from every side, a size
 * diagram beside you, where it is found ({@link BestiaryRange}), what it drops, its traits and habits, what it is good
 * for and what to read next ({@link BestiaryUses}), its account, and who hunts whom ({@link BestiaryEcology}). What is not learned yet is an empty frame with the bar that fills it.
 */
public final class BestiaryPage {
    /** Registers a clickable, tooltipped area on the book (the Ledger's hotspots). */
    @FunctionalInterface
    public interface Hot {
        void add(int x, int y, int w, int h, Runnable click, List<Component> tip);
    }

    /** What else of the Ledger a page leads to: your books, the skills you have trained, and opening either. */
    public record Links(List<Book> books, List<Skill> trained, Consumer<String> read, Consumer<Skill> open) {}

    /** How wide the list of creatures is; the page takes the rest. */
    public static final int LIST = 118;
    private static final int HABIT_LINES = 3, GUTTER = 16, ROW = 13, GAP = 4, STRIP_H = 54, WORDS_H = 40, HARM_H = 20, LOCK_H = 24, PLATE_MOST = 240, TEXT_GREEN = 0xFF3E6A2A;
    private static final StudyInk STUDY = new StudyInk("bestiary");
    private static final Map<String, ItemLike> KINDS = new LinkedHashMap<>();

    static {
        KINDS.put("monster", Items.IRON_SWORD);
        KINDS.put("boss", Items.NETHER_STAR);
        KINDS.put("creature", Items.WHEAT);
        KINDS.put("critter", Items.GLASS_BOTTLE);
        KINDS.put("townsfolk", Items.BELL);
    }

    public final ListSearch<Page> search = new ListSearch<>(BestiaryPage::words);
    private final LockedNames locked = new LockedNames();
    private String selected;
    /** Whether the selected creature's species is to be unfolded on the next draw ({@link #show}). */
    private boolean reveal;
    private BestiaryView sorted;
    private List<Page> pages = List.of(), nested = List.of();
    private List<Group<Page>> groups = List.of();
    private final ListFold fold = new ListFold();
    private final BestiaryAnatomy anatomy = new BestiaryAnatomy();
    private final BestiaryUses uses = new BestiaryUses();
    private final BestiaryPlates plates = new BestiaryPlates();
    private BestiaryRange range = new BestiaryRange(List.of());
    private List<String> rangeOf = List.of();

    /** Draws the spread between {@code lx} and {@code x1}. */
    public void draw(GuiGraphics g, Font font, BestiaryView view, int lx, int x1, int top, int bottom, Hot hot, Links links) {
        LedgerInk.text(g, font, tr("tab.bestiary"), lx, top, INK);
        LedgerInk.right(g, font, view.pages().size() + "/" + view.total(), lx + LIST, top, FADED);
        LedgerInk.bar(g, lx, top + 11, LIST, 4, view.total() == 0 ? 0 : view.pages().size() / (float) view.total(), GOLD);
        if (sorted != view) {
            sorted = view;
            pages = view.pages().stream().sorted(Comparator.comparing((Page p) -> name(p).getString(), String.CASE_INSENSITIVE_ORDER)).toList();
        }
        int y = search.draw(g, font, lx, top + 20, LIST, pages, filters(), hot);
        List<Page> kept = search.kept();
        if (kept.isEmpty()) {
            boolean found = locked.matches(search.typed(), view.locked(), id -> Bestiary.name(ResourceLocation.parse(id)));
            Component hint = found ? tr("bestiary.locked", search.typed().strip())
                    : search.active() ? tr("nature.no_match") : tr("bestiary.empty");
            LedgerInk.wrap(g, font, hint, lx, y + 3, LIST, found ? INK : FADED);
            return;
        }
        Page open = kept.stream().filter(p -> p.entity().equals(selected)).findFirst().orElse(kept.get(0));
        list(g, font, kept, search.active() ? 0 : view.unstudied(), open, lx, y, bottom, hot);
        if (reveal) {   // after the list, which has grouped what is kept: its species unfolds from the next frame
            reveal = false;
            if (open.entity().equals(selected)) select(open);
        }
        page(g, font, view, open, lx + LIST + GUTTER, x1, top, bottom, hot, links);
    }

    private static List<Filter<Page>> filters() {
        List<Filter<Page>> out = new ArrayList<>();
        KINDS.forEach((id, icon) -> out.add(new Filter<>("kind", id, icon, tr("bestiary.kind." + id), p -> p.kind().equals(id))));
        out.add(new Filter<>("progress", "open", Items.WRITABLE_BOOK, tr("bestiary.open"), p -> !p.track().complete()));
        out.add(new Filter<>("progress", "complete", Items.WRITTEN_BOOK, tr("bestiary.complete"), p -> p.track().complete()));
        return out;
    }

    /** What a page is found by: everything on it that is learned. */
    private static String words(Page p) {
        StringBuilder out = new StringBuilder(name(p).getString()).append(' ').append(tr("bestiary.kind." + p.kind()).getString());
        if (p.shows(Field.TAXON)) TaxonTooltips.systema().lineage(p.entity()).forEach(rank -> out.append(' ').append(rank));
        if (p.shows(Field.HABITAT)) BestiaryRange.of(p.habitat()).places().forEach(place -> out.append(' ').append(place.name().getString()));
        for (Drop d : p.drops()) item(d).ifPresent(i -> out.append(' ').append(i.getDescription().getString()));
        for (String harm : p.weaknesses()) out.append(' ').append(kind(harm).getString());
        for (String trait : p.traits()) BodyTrait.byId(trait).ifPresent(t -> out.append(' ').append(BestiaryEcology.name(t).getString()));
        if (p.abundance() != null && !p.abundance().isEmpty()) out.append(' ').append(tr("bestiary.abundance." + p.abundance()).getString());
        return out.toString();
    }

    /**
     * The creatures kept, each over its bar to the next unlock, a species' variants nested under their parent; then a
     * locked row for each of {@code unstudied}. A search shows every variant it keeps.
     */
    private void list(GuiGraphics g, Font font, List<Page> kept, int unstudied, Page open, int x, int y, int bottom, Hot hot) {
        if (!kept.equals(nested)) {
            nested = kept;
            groups = groups(kept);
        }
        boolean all = search.active();
        List<Line<Page>> lines = fold.lines(groups, all);
        int total = lines.size() + unstudied, rows = Math.max(1, (bottom - 12 - y) / ROW), from = search.scroll().from(total, rows, x, y, LIST, bottom - y);
        for (int i = from; i < Math.min(total, from + rows); i++, y += ROW) {
            if (i >= lines.size()) {
                LedgerInk.text(g, font, Component.literal("???"), x, y, FADED);
                continue;
            }
            Line<Page> line = lines.get(i);
            Page p = line.row();
            int in = line.nested() ? 8 : 0, end = line.folds() ? fold.arrow(g, font, line.group(), all, x + LIST, y, ROW, hot) : x + LIST;
            if (line.nested()) StudyInk.branch(g, x + 2, y);
            Component name = p == null ? line.group().name() : name(p);
            String fits = font.plainSubstrByWidth(name.getString(), end - x - in);
            boolean here = p == open || p == null && line.group().rest().contains(open) && !lines.contains(new Line<>(line.group(), open, true));
            LedgerInk.text(g, font, Component.literal(fits).withStyle(name.getStyle()), x + in, y, here ? GOLD : p == null ? FADED : INK);
            if (p == null) {
                if (!all) hot.add(x, y - 1, end - x, ROW, () -> fold.turn(line.group().id()), null);
                continue;
            }
            LedgerInk.bar(g, x + in, y + 9, LIST - in, 3, (float) p.track().nextFilled(), p.track().complete() ? GOLD : RESONANT);
            hot.add(x, y - 1, end - x, ROW, () -> select(p), p.track().next().map(u -> unlockTip(p, u)).orElse(null));
        }
        search.scroll().arrows(g, font, x, bottom - 9, rows, hot);
    }

    /** Opens a creature's page from elsewhere in the Ledger (the fish gallery's link): the search cleared, its species unfolded. */
    public void show(String entity) {
        search.find("");
        selected = entity;
        reveal = true;
    }

    /** Opens a creature's page, and its species in the list. */
    private void select(Page p) {
        selected = p.entity();
        groups.stream().filter(group -> group.head() == p || group.rest().contains(p)).findFirst().ifPresent(group -> fold.unfold(group.id()));
    }

    /** The pages kept as the list nests them, by name: a species under its parent, or under its scientific name when that is not among them. */
    private static List<Group<Page>> groups(List<Page> kept) {
        Map<String, Page> byId = new LinkedHashMap<>();
        kept.forEach(p -> byId.put(p.entity(), p));
        return Variants.of(List.copyOf(byId.keySet()), TaxonTooltips.systema()).stream().map(v -> {
            Page head = v.parent().map(byId::get).orElse(null);
            List<Page> rest = v.members().stream().map(byId::get).filter(p -> p != head).toList();
            return new Group<>(v.species(), head == null ? Component.literal(v.species()).withStyle(ChatFormatting.ITALIC) : name(head), head, rest);
        }).sorted(Comparator.comparing((Group<Page> group) -> group.name().getString(), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private void page(GuiGraphics g, Font font, BestiaryView view, Page p, int x, int x1, int top, int bottom, Hot hot, Links links) {
        int w = x1 - x;
        plates.studied(view);   // each sketch washed in watercolour as far as its creature is studied
        title(g, font, p, x, x1, top, hot);
        STUDY.track(g, font, p.track(), x, top + 28, w, hot);

        int half = (w - 10) / 2;
        int traits = BestiaryEcology.traitsHeight(font, p, half), eco = BestiaryEcology.rowHeight(p);
        // the words take no more than the smallest plates leave, the rest of a paragraph on hover (#1412); the plates take what the words leave
        int most = Math.max(2, (bottom - top - 49 - 96 - STRIP_H - 2 * GAP - eco - 2) / font.lineHeight);
        List<FormattedCharSequence> habits = clip(font, habits(p), half, HABIT_LINES), lore = clip(font, lore(p), half, most);
        int under = traits + (p.shows(Field.BEHAVIOUR) ? habits.size() * font.lineHeight : WORDS_H) + 2, words = Math.max(under + 18 + font.lineHeight, lore.size() * font.lineHeight) + 2;
        int y = top + 49, plateH = Math.max(96, Math.min(PLATE_MOST, bottom - y - STRIP_H - 2 * GAP - words - eco));
        int a = (w - GAP) * 66 / 100, cx = x + a + GAP, foot = y + plateH + GAP, poses = w * 34 / 100, bx = x + poses + GAP, b = w * 20 / 100, fx = bx + b + GAP;
        Field toLearn = p.shows(Field.SKETCH) ? harmToLearn(p) : null;
        boolean harms = !p.weaknesses().isEmpty() || !p.resistances().isEmpty();
        int figureH = plateH - 4 - (toLearn != null ? LOCK_H : harms ? HARM_H : 0);   // what hurts it stands under the figure
        LivingEntity model = p.shows(Field.SKETCH) ? plates.model(p.entity()) : null;
        boolean notes = p.shows(Field.POSES) && anatomy.any(p.entity());
        int figureW = notes ? a * 44 / 100 : a - 8;
        if (frame(g, font, p, Field.SKETCH, x, y, a, plateH, hot) && model != null) {
            plates.stand(p.entity(), model, x + (a - figureW) / 2, y + 2, figureW, figureH, BestiaryAnatomy.POSE);
        }
        if (frame(g, font, p, Field.TAXON, cx, y, x1 - cx, plateH, hot)) lineage(g, font, view, p, cx, y, x1 - cx, plateH, hot);
        if (frame(g, font, p, Field.POSES, x, foot, poses, STRIP_H, hot) && model != null) {
            int each = (poses - 4) / 3;
            float[] yaws = {BestiaryPlates.FRONT, BestiaryPlates.SIDE, BestiaryPlates.BACK};
            for (int i = 0; i < 3; i++) plates.stand(p.entity(), model, x + 2 + i * each, foot + 2, each, STRIP_H - 4, yaws[i]);
        }
        if (frame(g, font, p, Field.SIZE, bx, foot, b, STRIP_H, hot) && model != null) size(g, font, p, model, bx, foot, b, STRIP_H);
        int ty = foot + STRIP_H + GAP + 2, rx = x + half + 10, ey = ty + words;
        if (eco > 0) BestiaryEcology.stand(font, plates, p, x, ey, x1);
        plates.ink(g, x, y, w, ey + eco - y);
        if (notes && model != null) anatomy.draw(g, font, plates, p.entity(), model, x, y + 2, a, figureH, figureW);
        harms(g, p, x, y + plateH - HARM_H, a, hot);
        if (toLearn != null) STUDY.locked(g, font, p.track(), toLearn, p.track().unlock(toLearn).get(), x, y + plateH - LOCK_H, a, hot);

        found(g, font, p, fx, foot, x1, hot);
        drops(g, font, p, fx, foot + 25, x1, hot);

        BestiaryEcology.traits(g, font, view, p, x, ty, half, search::find, hot);
        if (frame(g, font, p, Field.BEHAVIOUR, x, ty + traits, half, WORDS_H, hot, false)) text(g, font, habits, habits(p), x, ty + traits, half, hot);
        uses.row(g, p, model, links, x, ty + under, x + half, hot);
        BestiaryUses.neighbours(g, font, view, p, x, ty + under + 19, x + half, this::select, hot);
        if (frame(g, font, p, Field.LORE, rx, ty, half, WORDS_H, hot, false)) text(g, font, lore, lore(p), rx, ty, half, hot);
        if (eco > 0) BestiaryEcology.row(g, font, view, p, x, ey, x1, this::select, hot);
    }

    // ---- The head of the page ----------------------------------------------------------------------------------

    /** The name, its scientific name under it, and on the right its kind and level and what its body is worth. */
    private static void title(GuiGraphics g, Font font, Page p, int x, int x1, int top, Hot hot) {
        g.pose().pushPose();
        g.pose().translate(x, top, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, name(p), 0, 0, INK, false);
        g.pose().popPose();
        int eyeX = x + Math.round(font.width(name(p)) * 1.25f) + 5;
        track(g, p, eyeX, top + 2, hot);
        if (p.lastDeath() != null && !p.lastDeath().empty()) lastIteration(g, p.lastDeath(), eyeX + 13, top + 1, hot);
        TaxonTooltips.systema().taxon(p.entity()).filter(t -> p.shows(Field.TAXON)).ifPresent(t ->
                LedgerInk.text(g, font, Component.literal(t.toString()).withStyle(ChatFormatting.ITALIC), x, top + 13, FADED));
        MutableComponent kind = tr("bestiary.kind." + p.kind());
        LedgerInk.right(g, font, kind.getString(), x1, top + 1, FADED);
        if (p.shows(Field.LEVEL)) levelPips(g, font, p, x1 - font.width(kind) - 3, top, hot);
        int fx = x1;
        if (p.armour() > 0) fx = figure(g, font, p.armour(), fx, top + 12, "hud/armor_full", hot, "bestiary.armour");
        if (p.damage() > 0) {
            fx = number(g, font, p.damage(), fx, top + 12);
            TextureAtlasSprite blow = Minecraft.getInstance().getMobEffectTextures().get(MobEffects.DAMAGE_BOOST);
            g.blit(fx - 11, top + 11, 0, 10, 10, blow);
            hot.add(fx - 11, top + 11, 24, 10, null, List.of(tr("bestiary.damage", read(p.damage()))));
            fx -= 17;
        }
        if (p.health() > 0) fx = figure(g, font, p.health(), fx, top + 12, "hud/heart/full", hot, "bestiary.health");
        if (p.abundance() != null && !p.abundance().isEmpty()) {
            MutableComponent word = tr("bestiary.abundance." + p.abundance());
            int aw = font.width(word);
            int colour = switch (p.abundance()) {
                case "gone" -> RED_INK;
                case "scarce" -> GOLD;
                case "plenty" -> TEXT_GREEN;
                default -> FADED;
            };
            LedgerInk.right(g, font, word.getString(), fx, top + 13, colour);
            hot.add(fx - aw, top + 12, aw, 10, null, List.of(tr("bestiary.abundance.tip", word)));
        }
        g.fill(x, top + 23, x1, top + 24, PAPER_EDGE);
    }

    /** The eye by the name: track the creature in the world ({@link BestiaryTrack}), or let it go (#2555). */
    private static void track(GuiGraphics g, Page p, int x, int y, Hot hot) {
        boolean on = BestiaryTrack.tracked(p.entity());
        BestiaryTrack.icon(g, x, y, on ? GOLD : FADED);
        hot.add(x - 2, y - 2, 11, 9, () -> BestiaryTrack.toggle(p.entity()), List.of(tr(on ? "bestiary.untrack" : "bestiary.track")));
    }

    /** The Last Iteration mark (#3243): skull, held/worn gear icons and applied effects, with full recap on hover. */
    private static void lastIteration(GuiGraphics g, com.cybersicilian.exile_core.bestiary.LastIteration death, int x, int y, Hot hot) {
        int cur = x;
        miniItem(g, new ItemStack(Items.SKELETON_SKULL), cur, y);
        cur += 10;
        List<Component> gearNames = new ArrayList<>();
        int shown = 0;
        for (String id : death.gear()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Item it = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
            if (it == null || it == Items.AIR) continue;
            ItemStack stack = new ItemStack(it);
            gearNames.add(stack.getHoverName());
            if (shown < 4) {
                miniItem(g, stack, cur, y);
                cur += 9;
                shown++;
            }
        }
        List<Component> effectNames = new ArrayList<>();
        for (String id : death.effects()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            var holder = rl == null ? Optional.<net.minecraft.core.Holder.Reference<net.minecraft.world.effect.MobEffect>>empty()
                    : BuiltInRegistries.MOB_EFFECT.getHolder(rl);
            if (holder.isEmpty()) continue;
            effectNames.add(holder.get().value().getDisplayName());
            if (shown < 6) {
                TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(holder.get());
                g.blit(cur, y, 0, 8, 8, sprite);
                cur += 9;
                shown++;
            }
        }
        List<Component> tip = new ArrayList<>();
        tip.add(tr("bestiary.last_iteration").withStyle(ChatFormatting.RED));
        if (!death.customName().isEmpty()) tip.add(Component.literal(death.customName()).withStyle(ChatFormatting.GOLD));
        if (!gearNames.isEmpty()) tip.add(tr("bestiary.last_iteration.gear", joinComponents(gearNames)).withStyle(ChatFormatting.GRAY));
        if (!effectNames.isEmpty()) tip.add(tr("bestiary.last_iteration.effects", joinComponents(effectNames)).withStyle(ChatFormatting.DARK_PURPLE));
        hot.add(x - 1, y - 1, Math.max(10, cur - x + 2), 10, null, tip);
    }

    private static void miniItem(GuiGraphics g, ItemStack stack, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    private static Component joinComponents(List<Component> items) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(items.get(i));
        }
        return out;
    }

    /**
     * The level against yours as skull pips ending at {@code x1} (#2475, {@link com.cybersicilian.exile.rules.LevelGap}):
     * grey below your band, white on it, yellow a band above, red two or more; the level shows on hover.
     */
    private static void levelPips(GuiGraphics g, Font font, Page p, int x1, int top, Hot hot) {
        var read = com.cybersicilian.exile.rules.LevelGap.Read.values()[Math.max(0, Math.min(3, p.read()))];
        ResourceLocation pip = com.cybersicilian.exile_core.combat.LevelPips.sprite(read);
        int x = x1 - read.pips * 9;
        for (int i = 0; i < read.pips; i++) g.blitSprite(pip, x + i * 9, top + 1, 8, 8);
        hot.add(x, top, read.pips * 9, 10, null, List.of(tr("bestiary.level", p.level())));
    }

    /** A vanilla icon and its figure, right-aligned at {@code x1}; returns the next one's right edge. */
    private static int figure(GuiGraphics g, Font font, int n, int x1, int y, String sprite, Hot hot, String tip) {
        int x = number(g, font, n, x1, y) - 11;
        if (sprite.startsWith("hud/heart")) g.blitSprite(ResourceLocation.withDefaultNamespace("hud/heart/container"), x, y - 1, 9, 9);
        g.blitSprite(ResourceLocation.withDefaultNamespace(sprite), x, y - 1, 9, 9);
        hot.add(x, y - 1, x1 - x, 10, null, List.of(tr(tip, read(n))));
        return x - 6;
    }

    private static int number(GuiGraphics g, Font font, int n, int x1, int y) {
        String s = read(n);
        LedgerInk.right(g, font, s, x1, y, INK);
        return x1 - font.width(s);
    }

    private static List<Component> unlockTip(Page p, Unlock u) { return STUDY.tip(p.track(), u); }

    // ---- The plates --------------------------------------------------------------------------------------------

    private boolean frame(GuiGraphics g, Font font, Page p, Field f, int x, int y, int w, int h, Hot hot) {
        return frame(g, font, p, f, x, y, w, h, hot, true);
    }

    private static boolean frame(GuiGraphics g, Font font, Page p, Field f, int x, int y, int w, int h, Hot hot, boolean always) {
        return STUDY.frame(g, font, p.track(), p.shows(f), f, x, y, w, h, hot, always);
    }

    /** What hurts it, under the sketch on the left, and what does not on the right. */
    private static void harms(GuiGraphics g, Page p, int x, int y, int w, Hot hot) {
        int at = x + 4;
        for (String k : p.weaknesses()) {
            harm(g, k, at, y, TEXT_GREEN, hot, tr("bestiary.weak", kind(k)));
            at += 19;
        }
        at = x + w - 20;
        for (String k : p.resistances()) {
            harm(g, k, at, y, RED_INK, hot, tr("bestiary.resists", kind(k)));
            at -= 19;
        }
    }

    /** What hurts it or what does not, whichever is still to learn first; null when both are known or it has neither. */
    private static Field harmToLearn(Page p) {
        for (Field f : List.of(Field.WEAKNESSES, Field.RESISTANCES)) if (!p.shows(f) && p.track().unlock(f).isPresent()) return f;
        return null;
    }

    private static void harm(GuiGraphics g, String kind, int x, int y, int colour, Hot hot, Component tip) {
        ResourceLocation sprite = ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/harm/" + kind);
        if (LedgerInk.has(sprite)) g.blitSprite(sprite, x, y, 16, 16);
        g.fill(x, y + 16, x + 16, y + 17, colour);
        hot.add(x, y, 16, 17, null, List.of(tip));
    }

    /** The creature beside you on one ground, both to scale, against a rule with a tick for each block. */
    private void size(GuiGraphics g, Font font, Page p, LivingEntity model, int x, int y, int w, int h) {
        LocalPlayer you = Minecraft.getInstance().player;
        float tall = model.getBbHeight(), wide = model.getBbWidth();
        PlateInk.Box drawn = plates.reach(p.entity(), model, BestiaryPlates.FRONT);
        float high = Math.max(tall, drawn.y1() - drawn.y0()), across = Math.max(wide, drawn.x1() - drawn.x0()), under = Math.max(0, drawn.y1());
        float yours = you == null ? 0 : you.getBbHeight(), yourW = you == null ? 0 : you.getBbWidth();
        int ground = y + h - 14, x0 = x + 9;
        float s = Math.min((ground - y - 8) / Math.max(0.5f, Math.max(high, yours)), (w - 22) / (across + yourW + 0.8f));
        int every = s >= 8 ? 1 : s >= 2 ? 5 : 10;
        g.vLine(x0 - 4, y + 4, ground, FADED);
        for (int block = 0; ground - block * s > y + 4; block += every) {
            int ty = Math.round(ground - block * s);
            g.hLine(x0 - 4, x0 - (block % (every * 5) == 0 ? 0 : 2), ty, FADED);
        }
        g.hLine(x0 - 4, x + w - 5, ground, FADED);
        float room = w - 14, used = (across + yourW + 0.6f) * s, left = x0 + 2 + Math.max(0, (room - used) / 2);
        if (you != null) plates.add(BestiaryPlates.YOU, you, x + 2, y + 2, w - 4, h - 4, left + yourW * s / 2, ground, s, BestiaryPlates.FRONT);
        plates.add(p.entity(), model, x + 2, y + 2, w - 4, h - 4, left + (yourW + 0.6f + across / 2 - (drawn.x0() + drawn.x1()) / 2) * s, ground - under * s, s, BestiaryPlates.FRONT);
        Component caption = tr("bestiary.size", round(tall), round(wide));
        LedgerInk.text(g, font, caption, x + (w - font.width(caption)) / 2, y + h - 11, FADED);
    }

    /** Its place in the Systema: kingdom down to its own name, then the studied creatures of its genus, one click away. */
    private void lineage(GuiGraphics g, Font font, BestiaryView view, Page p, int x, int y, int w, int h, Hot hot) {
        List<StudyInk.Kin> kin = kin(view, p).stream().map(k -> new StudyInk.Kin(name(k), () -> { if (search.kept().contains(k)) select(k); else show(k.entity()); })).toList();
        StudyInk.lineage(g, font, TaxonTooltips.systema().lineage(p.entity()), 2, kin, x, y, w, h, hot);
    }

    /** The other studied creatures of its genus whose own scientific name is learned. */
    private static List<Page> kin(BestiaryView view, Page p) {
        Optional<String> genus = TaxonTooltips.systema().taxon(p.entity()).map(Taxon::genus);
        return view.pages().stream().filter(o -> !o.entity().equals(p.entity()) && o.shows(Field.TAXON)
                && genus.isPresent() && TaxonTooltips.systema().taxon(o.entity()).map(Taxon::genus).equals(genus)).toList();
    }

    // ---- Found, drops and words --------------------------------------------------------------------------------

    private void found(GuiGraphics g, Font font, Page p, int x, int y, int x1, Hot hot) {
        if (!frame(g, font, p, Field.HABITAT, x, y, x1 - x, 24, hot, false)) return;
        if (!rangeOf.equals(p.habitat())) {
            rangeOf = p.habitat();
            range = BestiaryRange.of(rangeOf);
        }
        int ix = x;
        List<Component> unseen = new ArrayList<>();
        for (BestiaryRange.Place place : range.places()) {
            if (!place.pictured() || ix + 16 > x1) {
                unseen.add(place.name());
                continue;
            }
            g.fill(ix - 1, y + 1, ix + 17, y + 19, PAPER_EDGE);
            if (place.sprite() != null) g.blit(ix, y + 2, 0, 16, 16, place.sprite());
            else g.renderItem(place.item(), ix, y + 2);
            hot.add(ix - 1, y + 1, 18, 18, null, List.of(place.name()));
            ix += 20;
        }
        int room = x1 - ix - 2;
        if (unseen.isEmpty() || room < 24) return;
        int told = unseen.size();
        List<FormattedCharSequence> lines = font.split(listed(unseen, told), room);
        while (lines.size() > 2 && told > 1) lines = font.split(listed(unseen, --told), room);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), ix + 2, y + (lines.size() == 1 ? 6 : 1) + i * 9, INK, false);
        hot.add(ix, y, room, 20, null, unseen);
    }

    /** The first names, and how many more there are. */
    private static Component listed(List<Component> names, int told) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < told; i++) out.append(i == 0 ? "" : ", ").append(names.get(i));
        return told < names.size() ? out.append(" +" + (names.size() - told)) : out;
    }

    private static Optional<Item> item(Drop d) {
        return Optional.ofNullable(ResourceLocation.tryParse(d.item())).flatMap(BuiltInRegistries.ITEM::getOptional);
    }

    /** Each drop's own item, how many, and how likely when it is not certain; a click shows what it is used for. */
    private void drops(GuiGraphics g, Font font, Page p, int x, int y, int x1, Hot hot) {
        if (!frame(g, font, p, Field.DROPS, x, y, x1 - x, STRIP_H - 25, hot, false)) return;
        int ix = x;
        for (Drop d : p.drops()) {
            ItemStack stack = item(d).map(ItemStack::new).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) continue;
            String count = d.max() <= 1 ? "" : d.min() == d.max() ? Integer.toString(d.max()) : d.min() + "-" + d.max();
            String chance = d.chance() < 0.995 ? percent(d.chance()) : "";
            String under = count.isEmpty() || chance.isEmpty() ? count + chance : count + " " + chance;
            int w = Math.max(20, font.width(under));
            if (ix + w > x1) continue;
            g.renderItem(stack, ix + w / 2 - 8, y);
            if (!under.isEmpty()) LedgerInk.text(g, font, Component.literal(under), ix + (w - font.width(under)) / 2, y + 17, FADED);
            List<Component> tip = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
            if (!count.isEmpty()) tip.add(Component.literal(count).withStyle(ChatFormatting.GRAY));
            if (!chance.isEmpty()) tip.add(Component.literal(chance).withStyle(ChatFormatting.GRAY));
            tip.add(tr("bestiary.uses").withStyle(ChatFormatting.DARK_GRAY));
            hot.add(ix, y, w, 26, () -> LedgerRecipes.show(ItemThing.of(stack), Look.USING), tip);
            ix += w + 5;
        }
    }

    /** A drop's chance as a share, at your Precision (#2142): a tenth of a percent below 10%, whole above. */
    private static String percent(double chance) {
        return Figures.read(chance * 100, chance < 0.0995 ? 1 : 0, false, Senses.precision()) + "%";
    }

    /** A creature's health, armour or blow as you read it, at your Precision (#2142). */
    private static String read(int n) { return Figures.read(n, 0, false, Senses.precision()); }

    private static List<Component> habits(Page p) {
        return p.shows(Field.BEHAVIOUR) ? List.of(Component.translatable(p.behaviour())) : List.of();
    }

    /** The creature's account; one that has none yet has its lore line. */
    private static List<Component> lore(Page p) {
        if (!p.shows(Field.LORE)) return List.of();
        String account = account(p.entity());
        return List.of(Component.translatable(Language.getInstance().has(account) ? account : p.lore()));
    }

    /** The paragraphs folded at {@code w}, no more than {@code most} lines; a cut one ends in an ellipsis. */
    private static List<FormattedCharSequence> clip(Font font, List<Component> paragraphs, int w, int most) {
        List<FormattedCharSequence> all = paragraphs.stream().flatMap(c -> font.split(c, w).stream()).toList();
        if (all.size() <= most) return all;
        List<FormattedCharSequence> out = new ArrayList<>(all.subList(0, most));
        out.set(most - 1, FormattedCharSequence.composite(out.get(most - 1), FormattedCharSequence.forward("…", Style.EMPTY)));
        return out;
    }

    /** Writes the lines; when they were cut short, the whole paragraph is their tooltip. */
    private static void text(GuiGraphics g, Font font, List<FormattedCharSequence> lines, List<Component> whole, int x, int y, int w, Hot hot) {
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + i * font.lineHeight, INK, false);
        int all = whole.stream().mapToInt(c -> font.split(c, w).size()).sum();
        if (all > lines.size()) hot.add(x, y, w, lines.size() * font.lineHeight, null, whole);
    }

    // ---- Names -------------------------------------------------------------------------------------------------

    /** The key of a creature's account ({@code tools/bestiary/accounts.csv}), which stands in place of its lore line. */
    static String account(String entity) { return "exile_bestiary.account." + entity.replace(':', '.').replace('/', '.'); }

    static Component name(Page p) {
        return p.shows(Field.NAME) ? Bestiary.name(ResourceLocation.parse(p.entity())) : Component.literal("???");
    }

    /** A damage kind in words: its {@code exile_core.damage_kind.<id>} line, else the id itself (#242). */
    private static Component kind(String id) {
        return Component.translatableWithFallback("exile_core.damage_kind." + id, id.replace('_', ' '));
    }

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    /** One decimal, dropped when it is zero: 0.6, 2. */
    private static String round(float v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
