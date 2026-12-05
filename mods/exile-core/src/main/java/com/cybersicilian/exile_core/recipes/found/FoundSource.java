package com.cybersicilian.exile_core.recipes.found;

import static com.cybersicilian.exile_core.recipes.page.Paper.FADED;
import static com.cybersicilian.exile_core.recipes.page.Paper.INK;

import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.recipes.found.Found.Place;
import com.cybersicilian.exile_core.recipes.page.LaidPage;
import com.cybersicilian.exile_core.recipes.page.Paper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** {@link Found}'s answers as recipe pages: asked of the server when a thing is first looked up, and kept until the world is left. */
final class FoundSource implements RecipeBook.Source {
    private static final PageKind FOUND = PageKind.of(Paper.id("found"), Things.of(Items.CHEST)), GIVES = PageKind.of(Paper.id("gives"), Things.of(Items.IRON_PICKAXE));
    private static final int WIDTH = 150, ROW = 20, ROWS = 8;
    private static final Map<Found.Ask, List<Place>> TOLD = new HashMap<>();

    static void init() {
        RecipeBook.source(new FoundSource());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> TOLD.clear());
    }

    static void told(Found.Told news) {
        TOLD.put(news.ask(), news.places());
        RecipeBook.more();
    }

    private static PageKind kind(Look look) { return look == Look.MAKING ? FOUND : GIVES; }

    @Nullable
    private static Found.Ask ask(@Nullable Thing t, Look look) {
        if (t == null || t.stack().isEmpty()) return null;
        if (look == Look.USING && Block.byItem(t.stack().getItem()) == net.minecraft.world.level.block.Blocks.AIR) return null;
        return new Found.Ask(t.id(), look == Look.USING);
    }

    @Override
    public Collection<PageKind> kinds(@Nullable Thing t, Look look) { return ask(t, look) == null ? List.of() : List.of(kind(look)); }

    @Override
    public List<Leaf> leaves(PageKind kind, @Nullable Thing t, Look look) {
        Found.Ask ask = kind.equals(kind(look)) ? ask(t, look) : null;
        if (ask == null) return List.of();
        List<Place> places = TOLD.get(ask);
        if (places == null) {
            TOLD.put(ask, List.of());
            PacketDistributor.sendToServer(ask);
            return List.of();
        }
        List<Place> rows = places.stream().filter(FoundSource::met).sorted(Comparator.comparing(Place::kind).thenComparing(Comparator.comparing(Place::chance).reversed())).toList();
        List<Leaf> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i += ROWS) out.add(page(t, look, rows.subList(i, Math.min(rows.size(), i + ROWS))));
        return out;
    }

    @Override
    public List<Things> makers(PageKind kind) { return List.of(); }

    /** The block it comes from, if it comes from one. */
    private static Things block(Place p) {
        return p.kind() == Found.Kind.BLOCK ? BuiltInRegistries.ITEM.getOptional(p.at()).map(i -> Things.of(i)).orElse(Things.EMPTY) : Things.EMPTY;
    }

    private static boolean met(Place p) { return Known.knows(block(p)); }

    private static Leaf page(Thing t, Look look, List<Place> rows) {
        LaidPage page = new LaidPage(kind(look), null, WIDTH, rows.size() * ROW + 4).shownOnly().byHand(true);
        if (look == Look.MAKING) page.outputs().add(Things.of(t));
        else page.inputs().add(Things.of(t));
        int y = 2;
        for (Place p : rows) {
            page.show(icon(p), 2, y).text(name(p), 24, y + 1, INK);
            Component how = how(p);
            page.text(how, 24, y + 10, FADED);
            if (p.kind() == Found.Kind.ORE) page.tip(24, y, WIDTH - 24, 18, biomes(p));
            y += ROW;
        }
        return page;
    }

    private static Things icon(Place p) {
        return switch (p.kind()) {
            case BLOCK -> block(p);
            case CREATURE -> BuiltInRegistries.ENTITY_TYPE.getOptional(p.at()).map(SpawnEggItem::byId).map(e -> Things.of(e)).orElse(Things.EMPTY);
            case CHEST -> Things.of(Items.CHEST);
            case DEED -> Things.of(Items.FISHING_ROD);
            case ORE -> Things.of(Items.STONE);
        };
    }

    private static Component name(Place p) {
        return switch (p.kind()) {
            case BLOCK -> block(p).isEmpty() ? spoken(p.at()) : block(p).first().name();
            case CREATURE -> BuiltInRegistries.ENTITY_TYPE.getOptional(p.at()).map(e -> e.getDescription()).orElseGet(() -> spoken(p.at()));
            default -> spoken(p.at());
        };
    }

    /** A table's or a feature's id as words: its last part, unless its mod names it. */
    private static Component spoken(ResourceLocation id) {
        String key = id.toLanguageKey("loot_table");
        if (I18n.exists(key)) return Component.translatable(key);
        String last = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace('_', ' ');
        return Component.literal(last.isEmpty() ? id.toString() : Character.toUpperCase(last.charAt(0)) + last.substring(1));
    }

    private static Component how(Place p) {
        if (p.kind() == Found.Kind.ORE) return Paper.tr("found.heights", p.min(), p.max(), p.biomes().size());
        String n = p.min() == p.max() ? Integer.toString(p.max()) : p.min() + "-" + p.max(), percent = p.chance() >= 0.0995f ? Integer.toString(Math.round(p.chance() * 100)) : String.format("%.1f", p.chance() * 100);
        return Paper.tr("found.often", n, percent);
    }

    private static Component[] biomes(Place p) {
        return p.biomes().stream().limit(24).map(b -> (Component) Component.translatable(b.toLanguageKey("biome"))).toArray(Component[]::new);
    }
}
