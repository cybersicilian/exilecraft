package com.cybersicilian.exile_core.world.rewrite;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Structures build with the pack's blocks (docs/structure-rewrites.md). Every structure piece, from any mod, passes
 * through here after its own processors ({@code mixin.world.StructureRewriteMixin}), before Exile Wilderness's decor
 * motifs (#1864):
 * <ol>
 *   <li><b>Swaps.</b> A block the pack cut, merged or hid becomes the block that replaced it, keeping its facing and
 *   other shared properties ({@code "swaps"}, generated from the ledger by tools/structures/gen_ledger_swaps.py).
 *   Then a container with a loot table that Lootr would not make per-player becomes the vanilla stand-in Lootr takes,
 *   keeping the table ({@link LootHolds}).</li>
 *   <li><b>Stations</b>, in file order: a cut work station becomes the pack's own, chosen by the building around it
 *   (a crafting table is the stump of the building's wood, a furnace a stove of its stone): {@link Rule}.</li>
 * </ol>
 * The tables are data, {@code data/<ns>/exile/structure_rewrites/*.json}, merged in file order:
 * <pre>{ "wood_aliases": { "pine": ["spruce"] },
 *   "rules": [ { "from": "minecraft:crafting_table", "to": "exile_core:{wood}_crafting_stump" } ],
 *   "swaps": { "goety:pine_trapdoor": "meadow:pine_trapdoor" } }</pre>
 * Only pieces placed into a world are rewritten: a Create schematic or a Ponder scene keeps its blocks.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class StructureRewrites extends SimpleJsonResourceReloadListener {
    private static final StructureRewrites INSTANCE = new StructureRewrites();
    private static final AtomicBoolean FAILED = new AtomicBoolean();
    /** Blocks a stamp never takes besides containers and stations: doors, beds, ladders, jigsaws and the like. */
    private static final TagKey<Block> GUARDED = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "structure_rewrites/guarded"));

    /** One load of the tables. */
    private record Table(List<Rule> rules, Map<Block, Block> swaps, Map<String, List<String>> aliases) {
        static final Table EMPTY = new Table(List.of(), Map.of(), Map.of());

        /** Whether a block is a station some rule rewrites (a stamp never takes one). */
        boolean isStation(BlockState s) {
            for (Rule r : rules) {
                if (r.from().test(s)) return true;
            }
            return false;
        }

        boolean touches(BlockState s) {
            if (swaps.containsKey(s.getBlock())) return true;
            for (Rule r : rules) {
                if (r.from().test(s)) return true;
            }
            return false;
        }
    }

    private volatile Table table = Table.EMPTY;
    /** One block's rewrite outside a template, per state, filled on first use and cleared by a reload. */
    private final Map<BlockState, BlockState> singles = new java.util.concurrent.ConcurrentHashMap<>();

    private StructureRewrites() {
        super(new Gson(), "exile/structure_rewrites");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> rules = new ArrayList<>();
        Map<Block, Block> swaps = new HashMap<>();
        Map<String, List<String>> aliases = new HashMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("wood_aliases")) {
                    GsonHelper.getAsJsonObject(o, "wood_aliases").entrySet().forEach(e -> {
                        List<String> to = new ArrayList<>();
                        e.getValue().getAsJsonArray().forEach(v -> to.add(v.getAsString()));
                        aliases.put(e.getKey(), List.copyOf(to));
                    });
                }
                if (o.has("rules")) {
                    GsonHelper.getAsJsonArray(o, "rules").forEach(r -> rules.add(Rule.parse(r.getAsJsonObject())));
                }
                if (o.has("swaps")) {
                    GsonHelper.getAsJsonObject(o, "swaps").entrySet().forEach(e -> BlockMatch.block(e.getKey())
                            .ifPresent(from -> Rule.resolve(e.getValue().getAsString())
                                    .ifPresent(to -> swaps.put(from, to))));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad structure-rewrite file {}: {}", file, ex.getMessage());
            }
        });
        table = new Table(List.copyOf(rules), Map.copyOf(swaps), Map.copyOf(aliases));
        singles.clear();
        FAILED.set(false);
        ExileCore.LOGGER.info("Structure rewrites: {} rules, {} swaps", rules.size(), swaps.size());
    }

    /**
     * One block a code-built structure piece places ({@code mixin.world.StructurePieceRewriteMixin}: YUNG's mineshafts,
     * Twilight Forest's towers and the like), rewritten without a building to read: the ledger swap, else the first
     * station rule without a {@code near} condition, taking its first target that has no placeholder. Unchanged when
     * nothing applies.
     */
    public static BlockState rewriteOne(BlockState state) {
        Table t = INSTANCE.table;
        if (t.rules().isEmpty() && t.swaps().isEmpty()) return state;
        return INSTANCE.singles.computeIfAbsent(state, s -> {
            Block swap = t.swaps().get(s.getBlock());
            if (swap != null) return Rule.carry(s, swap);
            for (Rule r : t.rules()) {
                if (r.near() != null || !r.from().test(s)) continue;
                java.util.Optional<Block> to = r.plainTarget();
                if (to.isPresent()) return Rule.carry(s, to.get());
            }
            return s;
        });
    }

    /**
     * Tries the rule's multiblock stamps at {@code i}, in order (docs/plans/multiblock-upgrades.md): the first that
     * fits is placed, reworking the building around it.
     */
    private static boolean stamped(Rule rule, Piece p, int i, Map<String, List<String>> aliases, Predicate<BlockState> guarded) {
        if (rule.stamps().isEmpty()) return false;
        Rule.Fills fills = rule.fills(p, i, aliases);
        for (Stamp s : rule.stamps()) {
            if (s.place(p, i, fills, guarded)) return true;
        }
        return false;
    }

    /** A piece's processed blocks with the pack's rewrites in; the same list when none apply. */
    public static List<StructureBlockInfo> rewrite(ServerLevelAccessor level, List<StructureBlockInfo> infos,
                                                   StructurePlaceSettings settings) {
        if (!(level instanceof WorldGenRegion) && !(level instanceof ServerLevel)) return infos;
        Table t = INSTANCE.table;
        if (infos.stream().noneMatch(info -> t.touches(info.state()) || LootHolds.standIn(info, info.state()) != null)) {
            return infos;
        }
        try {
            Piece p = new Piece(infos, settings.getMirror(), settings.getRotation());
            for (int i = 0; i < p.size(); i++) {
                Block to = t.swaps().get(p.world(i).getBlock());
                if (to != null) p.set(i, Rule.carry(p.world(i), to), true);
                BlockState hold = LootHolds.standIn(infos.get(i), p.world(i));
                if (hold != null) p.set(i, hold, true);
            }
            Predicate<BlockState> guarded = s -> s.hasBlockEntity() || s.is(GUARDED) || t.isStation(s);
            for (Rule rule : t.rules()) {
                for (int i = 0; i < p.size(); i++) {
                    if (p.done(i) || !rule.applies(p, i)) continue;
                    if (stamped(rule, p, i, t.aliases(), guarded)) continue;
                    final int at = i;
                    rule.target(p, i, t.aliases()).ifPresent(to -> p.claim(at, Rule.carry(p.world(at), to)));
                }
            }
            return p.result();
        } catch (RuntimeException ex) {
            if (FAILED.compareAndSet(false, true)) {
                ExileCore.LOGGER.error("Structure rewrite failed; pieces place as built until the next reload", ex);
            }
            return infos;
        }
    }
}
