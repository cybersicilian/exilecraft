package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.command.FieldSupplies.Binding;
import com.cybersicilian.exile.rules.growth.Commission.Recipe;
import com.cybersicilian.exile_command.compat.CoreAssembly;
import com.cybersicilian.exile_command.role.work.CampNeeds;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A signed camp's production choices. This only quotes work. The resident must find and carry the listed items
 * before the last stroke can consume them. Plain goods use the usual commission rules. A tool keeps its actual parts.
 */
final class CampWorkshop {
    private static final String STICK = "minecraft:stick", WHEAT = "minecraft:wheat", SEEDS = "minecraft:wheat_seeds",
            COAL = "minecraft:coal", CHARCOAL = "minecraft:charcoal", PEG = "exile_core:wooden_peg";
    private static final net.minecraft.tags.TagKey<Item> HAMMERS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("exile_tinkers:hammerstones"));
    private final Map<ResourceLocation, Long> stock;
    private final String log, boards;

    CampWorkshop(Map<ResourceLocation, Long> stock) {
        this.stock = stock;
        log = most(ItemTags.LOGS, "minecraft:oak_log");
        boards = most(ItemTags.PLANKS, log.endsWith("_log") ? log.substring(0, log.length() - 4) + "_planks" : "minecraft:oak_planks");
    }

    private String most(net.minecraft.tags.TagKey<Item> tag, String fallback) {
        return stock.entrySet().stream().filter(e -> e.getValue() > 0 && new ItemStack(BuiltInRegistries.ITEM.get(e.getKey())).is(tag))
                .sorted(Map.Entry.<ResourceLocation, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(e -> e.getKey().toString()).findFirst().orElse(fallback);
    }

    private long have(String key) { return CampNeeds.count(stock, key); }

    /** Hold the next set of lashings and a handle back from doors and bedding. This is only a
     * budgeting view. The actual stock is debited at pickup and a second worker cannot spend it. */
    Map<ResourceLocation, Long> forFittings(CampNeeds needs) {
        if (!needs.tools()) return stock;
        var spare = new java.util.HashMap<>(stock);
        if (have(CampNeeds.BARK) >= 2 && have(CampNeeds.CORD) < 2) {
            reserve(spare, CampNeeds.BARK, 2);
        } else {
            reserve(spare, CampNeeds.CORD, 2);
            reserve(spare, CampNeeds.FIBRE, Math.max(0, 2 - have(CampNeeds.CORD)) * 3);
        }
        reserve(spare, STICK, 2);
        reserve(spare, log, 1);
        return Map.copyOf(spare);
    }

    private static void reserve(Map<ResourceLocation, Long> stock, String key, long count) {
        stock.computeIfPresent(ResourceLocation.parse(key), (id, n) -> n <= count ? null : n - count);
    }

    /** Allow only the short shelter chain. Use the pack's own stations and grid routes whenever immediately payable. */
    Optional<Recipe> route(String id, Optional<Recipe> grid) {
        if (grid.isPresent() && BuildCrafts.payable(grid.get(), stock)) return grid;
        Recipe proposal = switch (id) {
            case PEG -> new Recipe(Map.of(STICK, 1), 4);
            case CampNeeds.CORD -> new Recipe(Map.of(CampNeeds.FIBRE, 3), 1);
            case "exile_core:woven_panel" -> new Recipe(Map.of(STICK, 2, CampNeeds.FIBRE, 2), 1);
            case "exile_core:straw_stuffing" -> new Recipe(Map.of(CampNeeds.FIBRE, 1), 1);
            case "exile_core:workbench" -> new Recipe(Map.of(log, 4, boards, 3, CampNeeds.CORD, 1), 1);
            case "minecraft:cobblestone_stairs" -> new Recipe(Map.of("minecraft:cobblestone", 6), 4);
            case "minecraft:composter" -> new Recipe(Map.of(boards, 7), 1);
            case "minecraft:torch" -> new Recipe(Map.of(STICK, 1, have(COAL) > 0 ? COAL : CHARCOAL, 1), 4);
            case CHARCOAL -> new Recipe(Map.of(log, 2), 1);
            case STICK -> new Recipe(Map.of(boards, 2), 4);
            default -> id.startsWith("minecraft:") && id.endsWith("_stairs")
                    && new ItemStack(CampNeeds.item(id)).is(ItemTags.WOODEN_STAIRS)
                    ? new Recipe(Map.of(id.substring(0, id.length() - 7) + "_planks", 6), 4) : null;
        };
        if (proposal == null || proposal.inputs().keySet().stream().anyMatch(id2 -> CampNeeds.item(id2) == Items.AIR))
            return grid;
        return Optional.of(proposal);
    }

    static boolean whittle(String key) { return key.equals(PEG); }

    static int duration(String key) {
        return switch (key) {
            case "exile_core:straw_stuffing" -> 1200;
            case CHARCOAL -> 400;
            case CampNeeds.BREAD -> 600;
            default -> 0;
        };
    }

    /** One hammer and one cutting blank must be distinct pieces, even when drawn from the same stack. */
    private String hammer(String edge) {
        return stock.keySet().stream().filter(k -> BuiltInRegistries.ITEM.get(k).builtInRegistryHolder().is(HAMMERS))
                .map(ResourceLocation::toString).filter(k -> have(k) > (k.equals(edge) ? 1 : 0))
                .sorted(java.util.Comparator.comparing((String k) -> CampNeeds.EDGES.contains(k))
                        .thenComparing(java.util.Comparator.naturalOrder())).findFirst().orElse(null);
    }

    /** The player peels a log bare-handed. A worker owes the yard the same stripped log and one strip. */
    private Optional<BuildCrafts.Batch> peel() {
        var bark = CampNeeds.item(CampNeeds.BARK);
        if (bark == Items.AIR) return Optional.empty();
        long shortage = 2 - have(CampNeeds.BARK);
        var wood = stock.entrySet().stream().filter(e -> e.getValue() > 0)
                .filter(e -> CampNeeds.stripped(BuiltInRegistries.ITEM.get(e.getKey())) != Items.AIR)
                .sorted(Map.Entry.<ResourceLocation, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .toList();
        if (shortage <= 0 || wood.stream().mapToLong(Map.Entry::getValue).sum() < shortage) return Optional.empty();
        var log = BuiltInRegistries.ITEM.get(wood.getFirst().getKey());
        int n = (int) Math.min(shortage, wood.getFirst().getValue());
        return Optional.of(new BuildCrafts.Batch(bark, Map.of(log, n), n, n, false, ItemStack.EMPTY, false,
                120 * n, new ItemStack(CampNeeds.stripped(log), n)));
    }

    private Optional<BuildCrafts.Batch> tool(ServerLevel level, String target, String edge) {
        boolean knife = target.equals(CampNeeds.BLADE);
        if (edge == null && knife) return Optional.empty();
        var cost = new LinkedHashMap<String, Integer>();
        String hammer = hammer(edge);
        if (edge != null && hammer != null) {
            cost.merge(edge, 1, Integer::sum);
            cost.merge(hammer, 1, Integer::sum);
        } else if (!knife) {
            edge = STICK;
            cost.put(STICK, 1);
        } else return Optional.empty();
        String binding = have(CampNeeds.CORD) >= 2 ? CampNeeds.CORD : CampNeeds.BARK;
        if (!knife) {
            cost.merge(STICK, 1, Integer::sum);
            cost.put(binding, 2);
            cost.put(log, 1);
            cost.put(CampNeeds.BLADE, 1);
        }
        if (!paid(cost)) return Optional.empty();
        var output = CoreAssembly.form(level, CampNeeds.item(target), CampNeeds.item(edge),
                knife ? null : CampNeeds.item(binding));
        if (output.isEmpty()) return Optional.empty();
        return Optional.of(new BuildCrafts.Batch(output.getItem(), asItems(cost), 1, 1, false, output, !knife, 240));
    }

    private boolean paid(Map<String, Integer> cost) {
        return cost.entrySet().stream().allMatch(e -> have(e.getKey()) >= e.getValue());
    }

    private static Map<Item, Integer> asItems(Map<String, Integer> cost) {
        var parts = new LinkedHashMap<Item, Integer>();
        cost.forEach((id, n) -> parts.merge(CampNeeds.item(id), n, Integer::sum));
        return parts;
    }

    private Optional<BuildCrafts.Batch> simple(String key, int n, Map<String, Integer> cost) {
        if (!paid(cost) || CampNeeds.item(key) == Items.AIR) return Optional.empty();
        return Optional.of(new BuildCrafts.Batch(CampNeeds.item(key), asItems(cost), n, 1, false,
                ItemStack.EMPTY, false, duration(key)));
    }

    /** Borrow a knife, and prefer stone heads. A wooden replacement is possible if the local stone has run out. */
    Optional<BuildCrafts.Batch> first(ServerLevel level, CampNeeds need, Predicate<String> busy) {
        String edge = CampNeeds.EDGES.stream().filter(k -> have(k) > 0).findFirst().orElse(null);
        if (need.knife() && !busy.test(CampNeeds.BLADE)) {
            var blade = tool(level, CampNeeds.BLADE, edge);
            if (blade.isPresent()) return blade;
        }
        if (need.tools()) {
            var binding = CampNeeds.binding(stock);
            if (binding == Binding.TWIST && !busy.test(CampNeeds.CORD))
                return simple(CampNeeds.CORD, 1, Map.of(CampNeeds.FIBRE, 3));
            if (binding == Binding.PEEL && !busy.test(CampNeeds.BARK) && !busy.test(CampNeeds.CORD)) {
                var peeled = peel();
                if (peeled.isPresent()) return peeled;
            }
            if (have(CampNeeds.BLADE) > 0 && (binding == Binding.CORD || binding == Binding.BARK) && have(log) > 0) {
                for (String key : List.of("tconstruct:pickaxe", "tconstruct:hand_axe", "tconstruct:kama")) {
                    if (busy.test(key) || !(key.endsWith("pickaxe") ? need.pick() : key.endsWith("hand_axe") ? need.axe() : need.hoe()))
                        continue;
                    var formed = tool(level, key, edge);
                    if (formed.isPresent()) return formed;
                }
            }
        }
        if (need.meals() > 0 && !busy.test(CampNeeds.BREAD) && have(log) > 0) {
            // Grind gathered grain, knead, then bake on the ashes. The fire consumes one log per pair of loaves.
            var food = simple(CampNeeds.BREAD, 2, have(WHEAT) > 0 ? Map.of(log, 1, WHEAT, 1) : Map.of(log, 1, SEEDS, 4));
            if (food.isPresent()) return food;
        }
        if (need.sticks() && !busy.test(STICK) && have(boards) >= 2)
            return simple(STICK, 4, Map.of(boards, 2));
        return Optional.empty();
    }
}
