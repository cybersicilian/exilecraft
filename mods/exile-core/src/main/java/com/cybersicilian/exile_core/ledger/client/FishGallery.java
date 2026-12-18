package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPlates;
import com.cybersicilian.exile_core.bestiary.client.TaxonTooltips;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.FishingPage.Caught;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ItemLike;

/**
 * The Ledger's fish gallery (#350, #2709), the Nature chapter's fourth book beside the Bestiary, Herbarium and Lapidary:
 * on the left every species caught out of every fish a line brings up, each with its icon, its best length and its bar to
 * the next Bestiary stage (a catch is a study), then a "???" for each not yet caught; on the right the fish picked, with
 * its own creature's model inked as the Bestiary inks it, its scientific name once its page shows it, its best length against the record, the Tide Reader's hours, weather and
 * moon, and a link to its Bestiary page; under it the waters the Fishing level has opened, or, a click on "Bait" away,
 * every bait with its bite speed, luck and whether it works in lava (#2188). Over the list, the nearest town Angler's
 * fish of the day, with its hours (#1182).
 */
final class FishGallery {
    private static final int ROW = 18, ICON = 18, PLATE_H = 64;
    private static final Map<String, ItemLike> WATERS = new LinkedHashMap<>();

    static {
        WATERS.put("river", Items.SALMON);
        WATERS.put("cave", Items.POINTED_DRIPSTONE);
        WATERS.put("sky", Items.FEATHER);
        WATERS.put("sea", Items.COD);
        WATERS.put("lava", Items.LAVA_BUCKET);
        WATERS.put("night_storm", Items.LIGHTNING_ROD);
        WATERS.put("void", Items.ENDER_PEARL);
        WATERS.put("legendary", Items.HEART_OF_THE_SEA);
    }

    final ListSearch<Caught> search = new ListSearch<>(FishGallery::words);
    private String selected;
    /** The panel under the fish shows the baits instead of the waters. */
    private boolean showBaits;
    private final BestiaryPlates plates = new BestiaryPlates();

    /** Draws both pages; {@code toBestiary} opens a creature's Bestiary page. */
    void draw(LedgerCtx c, Consumer<String> toBestiary) {
        FishingPage page = FishingPage.latest;
        int x = c.lx(), w = w();
        int total = Math.max(page.total(), page.caught().size());
        c.text(tr("tab.fishing"), x, c.top(), INK);
        c.right(page.caught().size() + "/" + total, x + w, c.top(), FADED);
        LedgerInk.bar(c.g(), x, c.top() + 11, w, 4, total == 0 ? 0 : page.caught().size() / (float) total, GOLD);
        int top = ask(c, page.ask(), x, c.top() + 20);
        if (page.caught().isEmpty()) {
            c.wrap(tr("fishing.none"), x, top, FADED);
            waters(c, page, c.top() + 20);
            return;
        }
        List<Filter<Caught>> filters = new ArrayList<>();
        WATERS.forEach((id, icon) -> filters.add(new Filter<>("water", id, icon, tr("fishing.water." + id), f -> f.water().equals(id))));
        int y = search.draw(c.g(), c.font(), x, top, w, page.caught(), filters, c.hot());
        List<Caught> kept = search.kept();
        Caught open = page.caught().stream().filter(f -> f.item().equals(selected)).findFirst()
                .orElse(kept.isEmpty() ? page.caught().get(0) : kept.get(0));
        list(c, kept, search.active() ? 0 : total - page.caught().size(), open, x, y);
        int under = fish(c, open, toBestiary);
        waters(c, page, under + 8);
    }

    /**
     * The Angler's fish of the day as one row: its icon and name, its hours on the right (gold once brought today);
     * the water and town on hover. Returns the y under it, or {@code y} when no Angler is near.
     */
    private int ask(LedgerCtx c, FishingPage.Ask ask, int x, int y) {
        if (ask.item().isEmpty()) return y;
        ItemStack fish = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(ask.item())));
        String when = ask.done() ? tr("fishing.ask.done").getString() : ask.hours();
        int w = w(), room = w - ICON - (when.isEmpty() ? 0 : c.font().width(when) + 4);
        c.g().renderItem(fish, x, y);
        c.text(Component.literal(c.font().plainSubstrByWidth(tr("fishing.ask", fish.getHoverName()).getString(), room)), x + ICON, y + 4,
                ask.done() ? FADED : INK);
        if (!when.isEmpty()) c.right(when, x + w, y + 4, ask.done() ? GOLD : RESONANT);
        List<Component> tip = new ArrayList<>(List.of(fish.getHoverName(), tr("fishing.water." + ask.water()).copy().withStyle(ChatFormatting.GRAY)));
        if (!ask.hours().isEmpty()) tip.add(tr("fishing.hours", ask.hours()));
        tip.add(tr("fishing.ask.town", ask.town()).copy().withStyle(ChatFormatting.GRAY));
        c.hot().add(x, y - 1, w, ROW, () -> selected = ask.item(), tip);
        return y + ROW + 2;
    }

    /** The fish kept, then a locked row for each not yet caught. */
    private void list(LedgerCtx c, List<Caught> kept, int uncaught, Caught open, int x, int y) {
        int w = w(), all = kept.size() + uncaught, rows = Math.max(1, (c.bottom() - 11 - y) / ROW);
        int from = search.scroll().from(all, rows, x, y, w, c.bottom() - y);
        search.scroll().arrows(c.g(), c.font(), x, c.bottom() - 9, rows, c.hot());
        for (int i = from; i < Math.min(all, from + rows); i++, y += ROW) {
            if (i >= kept.size()) {
                c.text(Component.literal("???"), x + ICON, y + 4, FADED);
                continue;
            }
            Caught f = kept.get(i);
            Component name = name(f);
            String best = f.best() > 0 ? length(f.best()) : "";
            int room = w - ICON - (best.isEmpty() ? 0 : c.font().width(best) + 4);
            c.g().renderItem(stack(f), x, y);
            c.text(Component.literal(c.font().plainSubstrByWidth(name.getString(), room)), x + ICON, y + 1, f == open ? GOLD : INK);
            if (!best.isEmpty()) c.right(best, x + w, y + 1, FADED);
            if (f.stages() > 0) LedgerInk.bar(c.g(), x + ICON, y + 11, w - ICON, 3, f.stage() / (float) f.stages(), f.stage() >= f.stages() ? GOLD : RESONANT);
            c.hot().add(x, y - 1, w, ROW, () -> selected = f.item(), List.of(name, tr("fishing.water." + f.water()).copy().withStyle(ChatFormatting.GRAY)));
        }
    }

    /** The fish picked, at the head of the right page; returns the y under it. */
    private int fish(LedgerCtx c, Caught f, Consumer<String> toBestiary) {
        int x = c.rx(), w = w(), y = c.top();
        c.text(Component.literal(c.font().plainSubstrByWidth(name(f).getString(), w)), x, y, INK);
        String latin = latin(f);
        if (!latin.isEmpty()) c.text(Component.literal(latin).withStyle(ChatFormatting.ITALIC), x, y + 10, FADED);
        c.right(tr("fishing.water." + f.water()).getString(), x + w, y + 10, FADED);
        y += 22;
        plate(c, f, x, y, w);
        y += PLATE_H + 6;
        c.text(tr("fishing.best"), x, y, INK);
        c.right(f.best() > 0 ? length(f.best()) : tr("fishing.unmeasured").getString(), x + w, y, f.best() > 0 ? INK : FADED);
        y += 10;
        if (f.record() > 0) {
            LedgerInk.bar(c.g(), x, y, w, 4, (float) Math.min(1, f.best() / f.record()), f.best() >= f.record() ? GOLD : RESONANT);
            c.right(tr("fishing.record", length(f.record())).getString(), x + w, y + 6, FADED);
            y += 18;
        }
        if (!f.hours().isEmpty()) y = c.wrap(tr("fishing.hours", f.hours()), x, y, INK);
        if (!f.weather().isEmpty()) y = c.wrap(tr("fishing.weather", named(f.weather(), "fishing.sky.")), x, y, INK);
        if (!f.moon().isEmpty()) y = c.wrap(tr("fishing.moon", named(f.moon(), "fishing.phase.")), x, y, INK);
        if (!f.page().isEmpty()) {
            y += 4;
            Component link = tr("fishing.to_bestiary", f.stage(), f.stages());
            c.text(link.copy().withStyle(ChatFormatting.UNDERLINE), x, y, RESONANT);
            c.hot().add(x, y - 1, c.font().width(link), 10, () -> toBestiary.accept(f.page()), null);
            y += 10;
        } else {
            y = c.wrap(tr("fishing.no_page"), x, y + 4, FADED);
        }
        return y;
    }

    /**
     * The fish itself, side on, in the Bestiary's ink: its own creature's model (Tide's fish are creatures with models of
     * their own, as the other mods' fish are), else its item drawn large when it has no creature (Stardew Fishing's).
     */
    private void plate(LedgerCtx c, Caught f, int x, int y, int w) {
        LivingEntity model = f.creature().isEmpty() ? null : plates.model(f.creature());
        if (model != null) {
            plates.stand(f.creature(), model, x, y, w, PLATE_H, BestiaryPlates.SIDE);
            plates.ink(c.g(), x, y, w, PLATE_H);
            return;
        }
        c.g().pose().pushPose();
        c.g().pose().translate(x + w / 2f - 16, y + PLATE_H / 2f - 16, 0);
        c.g().pose().scale(2f, 2f, 1f);
        c.g().renderItem(stack(f), 0, 0);
        c.g().pose().popPose();
    }

    /** The waters, and which the Fishing level has opened; or the baits, one click away in the header. */
    private void waters(LedgerCtx c, FishingPage page, int y) {
        int x = c.rx();
        c.header(tr(showBaits ? "fishing.baits" : "fishing.waters"), x, y);
        Component other = tr(showBaits ? "fishing.waters" : "fishing.baits");
        c.right(other.getString(), x + w(), y, RESONANT);
        c.hot().add(x + w() - c.font().width(other), y - 1, c.font().width(other), 10, () -> showBaits = !showBaits, null);
        y += 20;
        if (showBaits) {
            baits(c, page, x, y);
            return;
        }
        for (FishingPage.WaterLine w : page.waters()) {
            if (y > c.bottom() - 10) return;
            c.text(tr("fishing.water." + w.water()), x, y, w.open() ? INK : FADED);
            String state = w.open() ? tr("fishing.open").getString()
                    : tr(w.perk().isEmpty() ? "fishing.at" : "fishing.at_node", w.level()).getString();
            c.right(state, x + w(), y, w.open() ? RESONANT : FADED);
            y += 11;
        }
        if (page.reader() && y <= c.bottom() - 20) c.wrap(tr("fishing.reader"), x, y + 6, FADED);
    }

    /** Each bait: its icon and name, then its bite speed and luck as figures, and a flame when it works in lava. */
    private static void baits(LedgerCtx c, FishingPage page, int x, int y) {
        if (page.baits().isEmpty()) {
            c.wrap(tr("fishing.bait.none"), x, y, FADED);
            return;
        }
        for (FishingPage.BaitLine b : page.baits()) {
            if (y > c.bottom() - ROW) return;
            ItemStack icon = baitIcon(b);
            Component name = b.id().startsWith(FishingPage.TAXON) ? tr("fishing.bait.taxon." + b.id().substring(FishingPage.TAXON.length()))
                    : b.critter() ? BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(b.id())).getDescription() : icon.getHoverName();
            String figures = tr("fishing.bait.figures", signed(b.speed()), signed(b.luck())).getString() + (b.lava() ? " " + tr("fishing.bait.lava_mark").getString() : "");
            c.g().renderItem(icon, x, y);
            c.text(Component.literal(c.font().plainSubstrByWidth(name.getString(), w() - ICON - c.font().width(figures) - 4)), x + ICON, y + 4, INK);
            c.right(figures, x + w(), y + 4, b.lava() ? GOLD : FADED);
            List<Component> hover = new ArrayList<>(List.of(name, tr("fishing.bait.speed", signed(b.speed())), tr("fishing.bait.luck", signed(b.luck()))));
            for (String d : b.draws()) hover.add(drawLine(d));
            if (b.crates() != 100) hover.add(tr("fishing.bait.crates", times(b.crates())));
            if (b.keep() > 0) hover.add(tr("fishing.bait.keep", b.keep()));
            hover.add(tr(b.lava() ? "fishing.bait.lavaproof" : "fishing.bait.burns").copy().withStyle(ChatFormatting.GRAY));
            c.hot().add(x, y - 1, w(), ROW, null, hover);
            y += ROW;
        }
    }

    /** An item bait is its item; a critter in a net is drawn by its spawn egg, else the net. */
    private static ItemStack baitIcon(FishingPage.BaitLine b) {
        ResourceLocation id = ResourceLocation.parse(b.id());
        if (!b.critter()) return new ItemStack(BuiltInRegistries.ITEM.get(id));
        if (b.id().startsWith(FishingPage.TAXON)) return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("exile_core", "netted_critter")));
        SpawnEggItem egg = SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.get(id));
        return new ItemStack(egg != null ? egg : BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("exile_core", "netted_critter")));
    }

    private static String signed(int n) { return (n < 0 ? "" : "+") + n; }

    /** A factor kept in percent, as the page writes it: 200 is "x2", 150 "x1.5". */
    private static String times(int percent) {
        return "x" + (percent % 100 == 0 ? String.valueOf(percent / 100) : String.valueOf(percent / 100.0));
    }

    /**
     * One draw of a bait, {@code key=percent}: a water's tag ({@code #exile_core:fishing/sea}) by the water's name,
     * another tag by its path, one fish by its item's name.
     */
    private static Component drawLine(String draw) {
        int cut = draw.lastIndexOf('=');
        String key = draw.substring(0, cut);
        String by = times(Integer.parseInt(draw.substring(cut + 1)));
        if (key.startsWith("#exile_core:fishing/")) return tr("fishing.bait.draws", tr("fishing.water." + key.substring(20)), by);
        if (key.startsWith("#")) return tr("fishing.bait.draws", key.substring(key.indexOf(':') + 1).replace('_', ' ').replace('/', ' '), by);
        ResourceLocation item = ResourceLocation.tryParse(key);
        return tr("fishing.bait.draws", item == null ? key : new ItemStack(BuiltInRegistries.ITEM.get(item)).getHoverName(), by);
    }

    /** What a fish is found by: its name, its water, its scientific name once learned, and when it bites. */
    private static String words(Caught f) {
        return name(f).getString() + " " + tr("fishing.water." + f.water()).getString() + " " + latin(f) + " " + f.hours() + " "
                + named(f.weather(), "fishing.sky.") + " " + named(f.moon(), "fishing.phase.");
    }

    /** Tide's weather ids (clear, rain, storm) or moon phase numbers (0 full to 7), as words: "Full moon, New moon". */
    private static String named(String csv, String prefix) {
        if (csv.isEmpty()) return "";
        List<String> words = new ArrayList<>();
        for (String id : csv.split(",")) words.add(tr(prefix + id).getString());
        return String.join(", ", words);
    }

    private static String latin(Caught f) {
        if (!f.named() || f.page().isEmpty()) return "";
        String taxon = TaxonTooltips.systema().species().get(f.page());
        return taxon == null ? "" : taxon;
    }

    private static ItemStack stack(Caught f) { return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(f.item()))); }

    private static Component name(Caught f) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(f.item())).getDescription(); }

    /** A length as Tide writes it: centimetres, or metres from a metre up. */
    static String length(double cm) {
        return cm >= 100 ? String.format(Locale.ROOT, "%.2f m", cm / 100) : String.format(Locale.ROOT, "%.1f cm", cm);
    }
}
