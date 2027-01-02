package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ledger.client.GoalPath.Rule;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/** A read-only planning tree. Never insert its nodes into ClientAdvancements or grant credit from the plan. */
final class AdvancementGuide implements GoalPath.Graph<ResourceLocation> {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("exile_core", "progress/routes.json");
    private static AdvancementGuide current;
    private final Map<ResourceLocation, AdvancementNode> nodes = new LinkedHashMap<>();
    private final Map<ResourceLocation, List<List<Rule<ResourceLocation>>>> rules = new HashMap<>();
    private final Map<ResourceLocation, List<ResourceLocation>> unlocks = new HashMap<>();
    private final List<ProgressIndex.Root> roots = new ArrayList<>();
    private final java.util.Set<ResourceLocation> building = new java.util.HashSet<>();

    record Plan(String family, int act, @Nullable String title) {
        boolean available() { return com.cybersicilian.exile_core.progress.client.ActCardClient.current() >= act; }
    }

    private final Map<ResourceLocation, Plan> plans = new HashMap<>();
    @Nullable Plan plan(ResourceLocation id) { return plans.get(id); }

    private final Map<ResourceLocation, String> operations = new HashMap<>();
    @Nullable String operation(ResourceLocation id) { return operations.get(id); }

    private record Spec(String icon, String title, String frame, String parent, List<List<String>> groups,
                        List<String> mods, List<String> items, Map<String, List<String>> links, List<String> any, Plan plan,
                        String operation) {
        boolean present() {
            return (mods == null || mods.stream().allMatch(ModList.get()::isLoaded))
                    && (items == null || items.stream().allMatch(i -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(i))));
        }

        AdvancementHolder holder(ResourceLocation id) {
            var iconItem = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(icon)).orElse(Items.BOOK);
            DisplayInfo display = new DisplayInfo(iconItem.getDefaultInstance(), Component.translatable(title),
                    Component.translatable(title + ".desc"), Optional.empty(),
                    AdvancementType.valueOf(frame.toUpperCase(Locale.ROOT)), false, false, false);
            return new AdvancementHolder(id, new Advancement(Optional.ofNullable(parent).map(ResourceLocation::parse),
                    Optional.of(display), AdvancementRewards.EMPTY, Map.of(), new AdvancementRequirements(groups), false));
        }
    }

    static void clear() { current = null; }

    static AdvancementGuide get() {
        if (current == null) {
            current = new AdvancementGuide();
            var file = Minecraft.getInstance().getResourceManager().getResource(FILE);
            if (file.isPresent()) try (Reader reader = file.get().openAsReader()) {
                current.read(reader);
            } catch (Exception e) {
                current = new AdvancementGuide();
                LogUtils.getLogger().warn("Cannot load advancement planner {}", FILE, e);
            }
        }
        return current;
    }

    private void read(Reader reader) {
        Gson gson = new Gson();
        Map<ResourceLocation, Spec> specs = new LinkedHashMap<>();
        JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e -> {
            Spec spec = gson.fromJson(e.getValue(), Spec.class);
            if (spec.present()) specs.put(ResourceLocation.parse(e.getKey()), spec);
        });
        for (var id : specs.keySet()) build(id, specs);
        for (var entry : ProgressIndex.entries()) {
            var root = nodes.get(entry.root());
            if (root == null) continue;
            roots.add(new ProgressIndex.Root(root, entry));
            TreeNodePosition.run(root);
        }
        for (var id : nodes.keySet()) {
            Spec spec = specs.get(id);
            if (spec.operation() != null) operations.put(id, spec.operation());
            if (spec.plan() != null) plans.put(id, spec.plan());
            rules.put(id, spec.groups().stream().map(group -> group.stream().map(key -> {
                var refs = spec.links() == null ? List.<String>of() : spec.links().getOrDefault(key, List.of());
                List<ResourceLocation> targets = refs.stream().map(ResourceLocation::parse).filter(nodes::containsKey).toList();
                if (spec.parent() == null && targets.size() > 1) {
                    // Lead with the previous chapter, then its Wayfinder order, then any remaining signatures.
                    var previous = targets.getFirst();
                    for (var r : roots) if (r.entry().root().equals(previous)) {
                        var ordered = new java.util.LinkedHashSet<ResourceLocation>();
                        ordered.add(previous);
                        for (var step : r.entry().route()) if (targets.contains(step)) ordered.add(step);
                        ordered.addAll(targets);
                        targets = List.copyOf(ordered);
                        break;
                    }
                }
                return new Rule<>(key, targets, spec.any() != null && spec.any().contains(key));
            }).toList()).toList());
        }
        for (var r : roots) {
            var chapter = r.entry().root();
            for (var group : groups(chapter)) for (var rule : group) for (var step : rule.targets())
                unlocks.computeIfAbsent(step, key -> new ArrayList<>()).add(chapter);
        }
    }

    /** Parents can follow their children in the files. Never cross a hidden or unavailable ancestor. */
    private AdvancementNode build(ResourceLocation id, Map<ResourceLocation, Spec> specs) {
        if (nodes.containsKey(id)) return nodes.get(id);
        Spec spec = specs.get(id);
        if (spec == null || !building.add(id)) return null;
        AdvancementNode parent = null;
        if (spec.parent() != null) {
            parent = build(ResourceLocation.parse(spec.parent()), specs);
            if (parent == null) { building.remove(id); return null; }
        }
        AdvancementNode node = new AdvancementNode(spec.holder(id), parent);
        if (parent != null) parent.addChild(node);
        nodes.put(id, node);
        building.remove(id);
        return node;
    }

    List<ProgressIndex.Root> roots() { return roots; }
    @Nullable AdvancementNode node(ResourceLocation id) { return nodes.get(id); }
    Component title(ResourceLocation id) { return nodes.get(id).holder().value().display().orElseThrow().getTitle(); }

    @Override public ResourceLocation chapter(ResourceLocation id) {
        var n = nodes.get(id);
        if (n == null) return null;
        while (n.parent() != null) n = n.parent();
        return n.holder().id();
    }

    @Override public List<List<Rule<ResourceLocation>>> groups(ResourceLocation id) {
        return rules.getOrDefault(id, List.of());
    }

    @Nullable Rule<ResourceLocation> rule(ResourceLocation step, String name) {
        for (var group : groups(step)) for (var rule : group) if (rule.name().equals(name)) return rule;
        return null;
    }

    List<ResourceLocation> links(ResourceLocation step, String name) {
        var rule = rule(step, name);
        return rule == null ? List.of() : rule.targets();
    }

    @Override public boolean done(ResourceLocation id) {
        var node = nodes.get(id);
        // Vanilla advancement holders compare by id, independent of the display tree that supplied them.
        var progress = node == null ? null : AdvancementsPage.progress().get(node.holder());
        return progress != null && progress.isDone();
    }

    @Override public boolean credited(ResourceLocation id, String name) {
        var node = nodes.get(id);
        var p = node == null ? null : AdvancementsPage.progress().get(node.holder());
        var cp = p == null ? null : p.getCriterion(name);
        return cp != null && cp.isDone();
    }

    List<ResourceLocation> opens(ResourceLocation step) { return unlocks.getOrDefault(step, List.of()); }

    @Nullable ResourceLocation nextChapter(ProgressIndex.Entry entry) {
        if (entry.act() != null) for (var root : roots) {
            Integer act = root.entry().act();
            if (act != null && act == entry.act() + 1) return root.entry().root();
        }
        return null;
    }
}
