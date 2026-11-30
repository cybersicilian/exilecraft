package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * How a worksite is built and worked, as the first page of its category: the pit kiln dug and lined, the charcoal pile
 * sealed, the campfire laid and lit with a bow drill. These things are made in the world, not in a grid, so a recipe
 * page alone can't teach them.
 *
 * <p>A guide is client data, {@code assets/<ns>/exile_guides/<name>.json}:
 * <pre>{
 *   "category": "exile_core:pit_kiln",          // the EMI category it opens
 *   "subjects": ["#exile_core:pottery/firable"],  // optional: looking up these items' recipes finds the guide
 *   "steps": [{"items": ["minecraft:dirt", "#c:cobblestones"]}, {}]   // one slot per step (cycling), or none
 * }</pre>
 * The words are lang keys: {@code <ns>.guide.<name>} is the title, {@code <ns>.guide.<name>.<n>} step n (from 1), or
 * a step's own {@code "text"} key. Any mod adds guides to its own categories by calling {@link #register} from its
 * EMI plugin with them.
 */
public final class GuidePages {
    private GuidePages() {}

    private static final String DIR = "exile_guides";

    /** One step: its number, an item slot (or empty) and its words. */
    record Step(int number, EmiIngredient items, Component text) {}

    /** Adds every guide whose category is one of these, before the category's other pages so it comes first. */
    public static void register(EmiRegistry registry, List<EmiRecipeCategory> categories) {
        Map<ResourceLocation, EmiRecipeCategory> byId = new TreeMap<>();
        for (EmiRecipeCategory c : categories) byId.put(c.getId(), c);
        Map<ResourceLocation, Resource> files = Minecraft.getInstance().getResourceManager()
                .listResources(DIR, rl -> rl.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> e : new TreeMap<>(files).entrySet()) {
            ResourceLocation file = e.getKey();
            String name = file.getPath().substring(DIR.length() + 1, file.getPath().length() - ".json".length());
            try (Reader reader = e.getValue().openAsReader()) {
                JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                EmiRecipeCategory category = byId.get(ResourceLocation.parse(o.get("category").getAsString()));
                if (category == null) continue;   // another plugin's category: it registers that guide itself
                parts(category, ResourceLocation.fromNamespaceAndPath(file.getNamespace(), name), o).forEach(registry::addRecipe);
            } catch (Exception ex) {
                ExileCore.LOGGER.error("EMI: bad guide {}", file, ex);
            }
        }
    }

    /**
     * A guide as pages no taller than {@link Guide#MAX_HEIGHT}: EMI clips a page taller than its window, and a small
     * window (or a large GUI scale) leaves little room, so long guides go on over several pages, "(2/3)".
     */
    static List<Guide> parts(EmiRecipeCategory category, ResourceLocation guide, JsonObject o) {
        String key = guide.getNamespace() + ".guide." + guide.getPath().replace('/', '.');
        List<Step> steps = new ArrayList<>();
        int n = 0;
        for (JsonElement s : o.getAsJsonArray("steps")) {
            JsonObject step = s.getAsJsonObject();
            n++;
            List<String> ids = new ArrayList<>();
            if (step.has("items")) for (JsonElement i : step.getAsJsonArray("items")) ids.add(i.getAsString());
            steps.add(new Step(n, anyOf(ids), Component.translatable(step.has("text") ? step.get("text").getAsString() : key + "." + n)));
        }
        List<EmiStack> subjects = new ArrayList<>();
        if (o.has("subjects")) {
            List<String> ids = new ArrayList<>();
            for (JsonElement i : o.getAsJsonArray("subjects")) ids.add(i.getAsString());
            for (EmiStack s : anyOf(ids).getEmiStacks()) if (!s.isEmpty()) subjects.add(s);
        }
        Component title = Component.translatable(key);
        List<List<Step>> chunks = new ArrayList<>();
        List<Step> chunk = new ArrayList<>();
        int used = Guide.headHeight(title);
        for (Step s : steps) {
            int h = Guide.stepHeight(s);
            if (!chunk.isEmpty() && used + h > Guide.MAX_HEIGHT) {
                chunks.add(chunk);
                chunk = new ArrayList<>();
                used = Guide.headHeight(title);
            }
            chunk.add(s);
            used += h;
        }
        if (!chunk.isEmpty()) chunks.add(chunk);
        List<Guide> pages = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Component head = chunks.size() == 1 ? title : Component.translatable("exile_core.emi.guide.part", title, i + 1, chunks.size());
            ResourceLocation id = guide.withPrefix("/guide/").withSuffix(i == 0 ? "" : "/" + (i + 1));
            pages.add(new Guide(category, id, head, chunks.get(i), subjects));
        }
        return pages;
    }

    static final class Guide extends Page {
        static final int MAX_HEIGHT = 160;   // fits EMI's recipe area in a 960-pixel window at GUI scale 3 (about 185)
        private static final int WIDTH = 150, SLOT_X = 14, TEXT_X = 36, TEXT_W = WIDTH - TEXT_X - 4;
        private final Component title;
        private final List<Step> steps;

        Guide(EmiRecipeCategory category, ResourceLocation id, Component title, List<Step> steps, List<EmiStack> subjects) {
            super(category, id, WIDTH, 0);
            this.title = title;
            this.steps = steps;
            outputs.addAll(subjects);
            int y = headHeight(title);
            for (Step s : steps) y += stepHeight(s);
            this.height = y + 1;
        }

        static int headHeight(Component title) { return 4 + textHeight(title, WIDTH - 8) + 3; }

        static int stepHeight(Step s) {
            return Math.max(s.items().isEmpty() ? 10 : 18, textHeight(s.text(), TEXT_W)) + 4;
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            int y = inkWrapped(w, title, 4, 4, WIDTH - 8, INK) + 3;
            for (Step s : steps) {
                ink(w, Component.literal(s.number() + "."), 4, y + (s.items().isEmpty() ? 0 : 5), FADED);
                if (!s.items().isEmpty()) w.addSlot(s.items(), SLOT_X, y);
                // a step with a slot centres one line of words on it; longer words start at its top
                int lines = textHeight(s.text(), TEXT_W) / 10;
                int ty = !s.items().isEmpty() && lines == 1 ? y + 5 : y;
                inkWrapped(w, s.text(), TEXT_X, ty, TEXT_W, INK);
                y += stepHeight(s);
            }
        }
    }
}
