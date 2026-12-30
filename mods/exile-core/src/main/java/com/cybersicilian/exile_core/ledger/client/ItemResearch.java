package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ui.client.dusk.CardPages.fact;
import static com.cybersicilian.exile_core.ui.client.dusk.CardTopic.*;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.rockhound.Assay;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents;

/** The same discovery-filtered previews as the Ledger. Never opens the book or requests pages. */
public final class ItemResearch {
    private ItemResearch() {}
    private static ItemStack hovered = ItemStack.EMPTY;
    private static RecipeView making, using;
    private static long since;
    private static int edition;

    public static void gather(GatherComponents e, ItemStack stack) {
        var thing = ItemThing.of(stack);
        if (!Known.visible(thing) || Known.previewing()) return;
        var sourceHint = ItemThing.source(stack);
        if (sourceHint != null) fact(e, SOURCES, "Field Notes", sourceHint.getString());
        long now = Util.getNanos();
        if (!ItemStack.isSameItemSameComponents(hovered, stack) || edition != RecipeBook.edition()) {
            hovered = stack.copyWithCount(1);
            edition = RecipeBook.edition();
            making = RecipeView.of(thing, RecipeBook.Look.MAKING);
            using = RecipeView.of(thing, RecipeBook.Look.USING);
            since = now;
        }
        // Don't start the recipe writers as the pointer sweeps across an inventory.
        if (now - since < 150_000_000L) return;
        long until = now + 1_000_000L;
        for (var recipe : making.examples(until, 2)) {
            String inputs = describe(recipe.inputs());
            if (!inputs.isBlank()) fact(e, CRAFTING, recipe.kind().title().getString(), inputs + " → " + stack.getHoverName().getString());
        }
        for (var recipe : using.examples(until, 3)) {
            String outputs = describe(recipe.outputs());
            if (!outputs.isBlank()) fact(e, CRAFTING, recipe.kind().title().getString(), "→ " + outputs);
        }
        var view = LedgerClient.latest;
        if (view == null) return;
        String id = thing.id().toString();
        for (var page : view.specimens().pages()) {
            if (!page.look().contains(id)) continue;
            if (page.shows(Field.TAXON)) fact(e, KNOWLEDGE, "Identity", page.latin());
            if (page.shows(Field.SIZE) && page.hardness() > 0)
                fact(e, KNOWLEDGE, "Hardness", Double.toString(page.hardness()));
            var track = page.track();
            fact(e, KNOWLEDGE, "Studies", track.next().map(n -> track.studies() + " / " + n.at() + " to next discovery")
                    .orElse("Complete"));
        }
        for (var page : view.bestiary().pages()) {
            if (!page.shows(Field.DROPS) || page.drops().stream().noneMatch(drop -> drop.item().equals(id))) continue;
            var entity = ResourceLocation.tryParse(page.entity());
            if (entity == null) continue;
            String source = Component.translatable(entity.toLanguageKey("entity")).getString();
            String habitat = page.shows(Field.HABITAT) ? page.habitat().stream().limit(3)
                    .map(ItemResearch::place).collect(Collectors.joining(", ")) : "";
            fact(e, SOURCES, "Drops", habitat.isBlank() ? source : source + " · " + habitat);
        }
    }

    private static String place(String id) {
        var key = ResourceLocation.tryParse(id.startsWith("#") ? id.substring(1) : id);
        if (key == null) return "";
        String words = key.getPath().replaceFirst("^.*/", "").replaceFirst("^is_", "").replace('_', ' ');
        return Component.translatableWithFallback(key.toLanguageKey("biome"), words).getString();
    }

    /** An ingredient can mix familiar and undiscovered alternatives. Pick one visible example. */
    private static String describe(List<Things> groups) {
        var parts = new java.util.ArrayList<String>();
        for (var group : groups) {
            if (group.isEmpty()) continue;
            var option = group.options().stream().filter(Known::visible)
                    .filter(t -> !(t instanceof ItemThing) || !Assay.hidden(Assay.id(t.stack()))).findFirst();
            if (option.isEmpty()) return "";
            parts.add((group.amount() > 1 ? group.amount() + " × " : "") + option.get().name().getString());
        }
        return String.join(" + ", parts);
    }
}
