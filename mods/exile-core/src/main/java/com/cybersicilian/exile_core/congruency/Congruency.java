package com.cybersicilian.exile_core.congruency;

import com.cybersicilian.exile.rules.congruency.CongruencyAudit;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.data.SkillXpTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.ComposterBlock;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

/**
 * The congruency audit over the live game (Ian, 28 Nov 2026: every piece works with every system its siblings work
 * with). For each family in {@link CongruencyTable} it gathers each member's traits and reports the ones most
 * siblings have and it lacks:
 * <ul>
 *   <li>{@code item_tag:<id>} and {@code block_tag:<id>}: every tag (c:, minecraft:, mod tags)</li>
 *   <li>{@code recipe_in:<type>} and {@code recipe_out:<type>}: every recipe type it feeds or comes from (crafting,
 *       smelting, Create milling, Tinkers melting, AE2 inscribing...), so a missing Create or Tinkers recipe shows</li>
 *   <li>{@code fuel}, {@code compost}, {@code edible}</li>
 *   <li>Exile Core's own systems: {@code skill_xp:<skill>}, {@code furniture}, {@code food_table}</li>
 * </ul>
 */
public final class Congruency {
    private Congruency() {}

    public static List<CongruencyAudit.Gap> run(MinecraftServer server) {
        return run(server, Set.of());
    }

    /**
     * The audit with the mods named in {@code skip} left out: their items, their recipes (by recipe or type id) and
     * their tags. For a dev run that adds a mod without the pack's data pack, whose raw content the pack would reshape.
     */
    public static List<CongruencyAudit.Gap> run(MinecraftServer server, Set<String> skip) {
        Map<Item, Set<String>> recipeTraits = recipeTraits(server, skip);
        List<CongruencyAudit.Gap> gaps = new ArrayList<>();
        CongruencyTable table = CongruencyTable.INSTANCE;
        for (Map.Entry<String, ResourceLocation> fam : table.families().entrySet()) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, fam.getValue());
            Map<String, Set<String>> traits = new LinkedHashMap<>();
            for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                Item item = h.value();
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                if (skip.contains(id.getNamespace())) continue;
                Set<String> t = traits(item, h, recipeTraits);
                t.removeIf(trait -> skipped(trait, skip));
                traits.put(id.toString(), t);
            }
            gaps.addAll(CongruencyAudit.audit(fam.getKey(), traits, Set.of("item_tag:" + fam.getValue()),
                    table.exceptions(), table.threshold()));
        }
        return gaps;
    }

    static Set<String> traits(Item item, Holder<Item> holder, Map<Item, Set<String>> recipeTraits) {
        Set<String> t = new HashSet<>();
        holder.tags().forEach(k -> t.add("item_tag:" + k.location()));
        ItemStack stack = new ItemStack(item);
        if (stack.getBurnTime(RecipeType.SMELTING) > 0) t.add("fuel");
        // The NeoForge data map is the composter's authority; the vanilla map is only its seed.
        if (item.builtInRegistryHolder().getData(NeoForgeDataMaps.COMPOSTABLES) != null
                || ComposterBlock.COMPOSTABLES.containsKey(item)) t.add("compost");
        if (stack.getFoodProperties(null) != null) t.add("edible");
        if (FoodTable.INSTANCE.forStack(stack, null) != null) t.add("food_table");
        if (item instanceof BlockItem bi) {
            bi.getBlock().builtInRegistryHolder().tags().forEach(k -> t.add("block_tag:" + k.location()));
            var state = bi.getBlock().defaultBlockState();
            SkillXpTable.Award a = SkillXpTable.INSTANCE.forBlock(state);
            if (a != null && a.xp() > 0) t.add("skill_xp:" + a.skill().id());
            if (FurnitureTable.INSTANCE.forBlock(state) != null) t.add("furniture");
        }
        t.addAll(recipeTraits.getOrDefault(item, Set.of()));
        return t;
    }

    /** A tag trait ({@code item_tag:ns:path}, {@code block_tag:ns:path}) of a skipped mod's tag. */
    private static boolean skipped(String trait, Set<String> skip) {
        if (!trait.startsWith("item_tag:") && !trait.startsWith("block_tag:")) return false;
        ResourceLocation tag = ResourceLocation.tryParse(trait.substring(trait.indexOf(':') + 1));
        return tag != null && skip.contains(tag.getNamespace());
    }

    /** Index recipe types only for members of the audited families. Rebuild on each run to pick up tag changes. */
    static Map<Item, Set<String>> recipeTraits(MinecraftServer server, Set<String> skip) {
        Map<Item, Set<String>> out = new HashMap<>();
        for (ResourceLocation family : CongruencyTable.INSTANCE.families().values()) {
            for (Holder<Item> member : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, family))) {
                out.computeIfAbsent(member.value(), k -> new HashSet<>());
            }
        }
        if (out.isEmpty()) return out;
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) {
            ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(r.value().getType());
            if (type == null || skip.contains(type.getNamespace()) || skip.contains(r.id().getNamespace())) continue;
            try {
                String input = "recipe_in:" + type;
                for (Ingredient ing : r.value().getIngredients()) {
                    for (ItemStack stack : ing.getItems()) {
                        Set<String> traits = out.get(stack.getItem());
                        if (traits != null) traits.add(input);
                    }
                }
                ItemStack result = r.value().getResultItem(server.registryAccess());
                Set<String> traits = result.isEmpty() ? null : out.get(result.getItem());
                if (traits != null) traits.add("recipe_out:" + type);
            } catch (RuntimeException ignored) {
                // a recipe that cannot list its ingredients outside a real craft is skipped
            }
        }
        return out;
    }

    /** Runs the audit, writes the full report to logs/exile-congruency.txt and logs a one-line summary. */
    public static List<CongruencyAudit.Gap> report(MinecraftServer server) {
        List<CongruencyAudit.Gap> gaps = run(server);
        StringBuilder sb = new StringBuilder("# Exile Core congruency audit: ").append(gaps.size()).append(" gaps\n");
        sb.append("# family\tmember\tmissing trait\tshare of siblings with it\n");
        for (CongruencyAudit.Gap g : gaps) {
            sb.append(g.family()).append('\t').append(g.member()).append('\t').append(g.trait())
                    .append('\t').append(String.format("%.0f%%", g.share() * 100)).append('\n');
        }
        Path file = FMLPaths.GAMEDIR.get().resolve("logs").resolve("exile-congruency.txt");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, sb.toString());
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Could not write {}: {}", file, ex.getMessage());
        }
        if (gaps.isEmpty()) ExileCore.LOGGER.info("Exile Core congruency: {} families, no gaps", CongruencyTable.INSTANCE.families().size());
        else ExileCore.LOGGER.warn("Exile Core congruency: {} gaps in {} families; see {}", gaps.size(),
                CongruencyTable.INSTANCE.families().size(), file);
        return gaps;
    }
}
