package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.recipes.FluidThing;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** One live example per requested output on the selected step, below the tree. */
final class AdvancementRecipes {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("exile_core", "progress/recipes.json");
    private record Example(Thing item, Leaf leaf, String inputs, String catalysts) {
        Example(Thing item, Leaf leaf) {
            this(item, leaf, ingredients(leaf.inputs()), ingredients(leaf.catalysts()));
        }
    }

    private final List<Example> examples = new ArrayList<>();
    // Render-thread only. Keep one immutable index per active pack set, including across book reopens.
    private static Map<ResourceLocation, List<ResourceLocation>> targets;
    private static int generation;
    private int seen = -1;

    static void clear() {
        targets = null;
        generation++;
    }

    private ResourceLocation step;
    private int edition = -1, cursor, index;
    @Nullable private RecipeView pending;

    private static Map<ResourceLocation, List<ResourceLocation>> load() {
        Map<ResourceLocation, List<ResourceLocation>> out = new HashMap<>();
        var resource = Minecraft.getInstance().getResourceManager().getResource(FILE).orElse(null);
        if (resource == null) return Map.of();
        try (Reader in = resource.openAsReader()) {
            for (var entry : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
                List<ResourceLocation> ids = new ArrayList<>();
                for (var id : entry.getValue().getAsJsonArray()) ids.add(ResourceLocation.parse(id.getAsString()));
                out.put(ResourceLocation.parse(entry.getKey()), List.copyOf(ids));
            }
        } catch (Exception ex) {
            LogUtils.getLogger().warn("Can't read {}", FILE, ex);
        }
        return Map.copyOf(out);
    }

    /** Spend at most one RecipeView slice per frame, even on a route with many alternatives. */
    private void read(ResourceLocation id) {
        if (seen != generation || !id.equals(step) || edition != RecipeBook.edition()) {
            seen = generation;
            step = id;
            edition = RecipeBook.edition();
            cursor = index = 0;
            examples.clear();
            pending = null;
        }
        if (targets == null) targets = load();
        List<ResourceLocation> ids = targets.getOrDefault(id, List.of());
        while (pending == null && cursor < ids.size()) {
            var item = BuiltInRegistries.ITEM.getOptional(ids.get(cursor++)).orElse(null);
            if (item == null) continue;
            var stack = item.getDefaultInstance();
            if (!stack.isEmpty()) pending = RecipeView.guide(ItemThing.of(stack));
        }
        if (pending == null) return;
        pending.read();
        if (!pending.leaves().isEmpty()) {
            examples.add(new Example(pending.thing, pending.leaves().get(0)));
            pending = null;
        } else if (pending.empty()) pending = null;
    }

    /** Return the bottom of the remaining tree area. Missing mods and steps without recipes need no space. */
    int draw(LedgerCtx c, ResourceLocation id) {
        read(id);
        if (examples.isEmpty()) return c.bottom();
        Example example = examples.get(index);
        Leaf leaf = example.leaf();
        int x = c.rx(), w = LedgerCtx.w();
        int h = Math.min(112, (c.bottom() - c.top()) / 3);
        int y = c.bottom() - h;
        LedgerInk.slip(c.g(), x, y, w, h, false);
        Component title = example.item().name().copy().append(" · ").append(leaf.kind().title());
        int controls = examples.size() > 1 ? 48 : 0;
        c.text(Component.literal(c.font().plainSubstrByWidth(title.getString(), w - controls - 10)), x + 5, y + 4, LedgerScreen.GOLD);
        if (controls > 0) {
            c.right((index + 1) + "/" + examples.size() + " ▶", x + w - 5, y + 4, LedgerScreen.INK);
            c.hot().add(x + w - controls, y, controls, 16, () -> index = (index + 1) % examples.size(),
                    List.of(examples.get((index + 1) % examples.size()).item().name()));
        }
        String ingredients = example.inputs();
        int lines = 0;
        for (var line : c.font().split(Component.literal(ingredients), w - 10)) {
            if (lines == 2) break;
            c.g().drawString(c.font(), line, x + 5, y + 16 + lines++ * c.font().lineHeight, LedgerScreen.INK, false);
        }

        int top = y + 19 + lines * c.font().lineHeight;
        int room = c.bottom() - top - 4;
        float scale = Math.min(1f, Math.min((w - 10f) / Math.max(1, leaf.width()), room / (float) Math.max(1, leaf.height())));
        int left = x + (w - Math.round(scale * leaf.width())) / 2;
        int mx = (int) Math.floor((c.mouseX() - left) / scale), my = (int) Math.floor((c.mouseY() - top) / scale);
        c.g().pose().pushPose();
        try {
            c.g().pose().translate(left, top, 0);
            c.g().pose().scale(scale, scale, 1f);
            Known.preview(() -> {
                leaf.draw(c.g(), c.font(), mx, my);
                return null;
            });
        } finally {
            c.g().pose().popPose();
        }
        if (c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y && c.mouseY() < y + h) {
            List<Component> tip = new ArrayList<>();
            Leaf.Spot spot = Known.preview(() -> leaf.at(mx, my));
            if (spot != null && spot.thing() != null) tip.add(spot.thing().name());
            tip.add(title);
            tip.add(Component.literal(ingredients));
            if (!example.catalysts().isEmpty()) tip.add(Component.literal("+ " + example.catalysts()));
            boolean known = Known.visible(example.item()) && RecipeBook.shows(leaf);
            if (known) tip.add(LedgerRecipes.makingTip());
            Runnable click = known ? LedgerRecipes.making(example.item().stack()) : null;
            c.hot().add(x, y, w - controls, 16, click, tip);
            c.hot().add(x, y + 16, w, h - 16, click, tip);
        }
        return y;
    }

    /** Count repeated grid slots together. Use the same representative for equivalent ingredients. */
    private static String ingredients(List<Things> slots) {
        Map<String, Long> amounts = new LinkedHashMap<>();
        for (Things slot : slots) {
            if (slot.isEmpty()) continue;
            Thing item = slot.options().stream().filter(t -> !RecipeBook.hidden(t)).findFirst().orElse(slot.first());
            String name = (item instanceof FluidThing ? "mB " : "× ") + item.name().getString();
            amounts.merge(name, slot.amount(), Long::sum);
        }
        List<String> parts = new ArrayList<>();
        amounts.forEach((name, n) -> parts.add(n + " " + name));
        return String.join(" + ", parts);
    }
}
