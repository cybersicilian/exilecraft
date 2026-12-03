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
 *   other shared properties ({@code "swaps"}, generated from the ledger by tools/structures/gen_ledger_swaps.py).</li>
 *   <li><b>Stations</b>, in file order: a cut work station becomes the pack's own, chosen by the building around it
 *   (a crafting table is the stump of the building's wood, a furnace a stove of its stone): {@link Rule}.</li>
 * </ol>
 * The tables are data, {@code data/<ns>/exile/structure_rewrites/*.json}, merged in file order:
 * <pre>{ "wood_aliases": { "pine": ["spruce"] }, "state_aliases": { "extended=true": ["state=extended"] },
 *   "rules": [ { "from": "minecraft:crafting_table", "to": "exile_core:{wood}_crafting_stump" } ],
 *   "swaps": { "goety:pine_trapdoor": "meadow:pine_trapdoor" } }</pre>
 * Only pieces placed into a world are rewritten: a Create schematic or a Ponder scene keeps its blocks.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class StructureRewrites extends SimpleJsonResourceReloadListener {
    private static final StructureRewrites INSTANCE = new StructureRewrites();
    private static final AtomicBoolean FAILED = new AtomicBoolean();

    /** One load of the tables: wood aliases for {@code {wood}}, and state renames for {@link Rule#carry}. */
    private record Table(List<Rule> rules, Map<Block, Block> swaps, Map<String, List<String>> aliases,
                         Map<String, List<String>> states) {
        static final Table EMPTY = new Table(List.of(), Map.of(), Map.of(), Map.of());

        boolean touches(BlockState s) {
            if (swaps.containsKey(s.getBlock())) return true;
            for (Rule r : rules) {
                if (r.from().test(s)) return true;
            }
            return false;
        }
    }

    private volatile Table table = Table.EMPTY;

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
        Map<String, List<String>> states = new HashMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                lists(o, "wood_aliases", aliases);
                lists(o, "state_aliases", states);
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
        table = new Table(List.copyOf(rules), Map.copyOf(swaps), Map.copyOf(aliases), Map.copyOf(states));
        FAILED.set(false);
        ExileCore.LOGGER.info("Structure rewrites: {} rules, {} swaps", rules.size(), swaps.size());
    }

    /** Reads {@code o[key]}, an object of string lists, into {@code into}; a later file's key replaces an earlier's. */
    private static void lists(JsonObject o, String key, Map<String, List<String>> into) {
        if (!o.has(key)) return;
        GsonHelper.getAsJsonObject(o, key).entrySet().forEach(e -> {
            List<String> to = new ArrayList<>();
            e.getValue().getAsJsonArray().forEach(v -> to.add(v.getAsString()));
            into.put(e.getKey(), List.copyOf(to));
        });
    }

    /** A piece's processed blocks with the pack's rewrites in; the same list when none apply. */
    public static List<StructureBlockInfo> rewrite(ServerLevelAccessor level, List<StructureBlockInfo> infos,
                                                   StructurePlaceSettings settings) {
        if (!(level instanceof WorldGenRegion) && !(level instanceof ServerLevel)) return infos;
        Table t = INSTANCE.table;
        if (t.rules().isEmpty() && t.swaps().isEmpty()) return infos;
        if (infos.stream().noneMatch(info -> t.touches(info.state()))) return infos;
        try {
            Piece p = new Piece(infos, settings.getMirror(), settings.getRotation());
            for (int i = 0; i < p.size(); i++) {
                Block to = t.swaps().get(p.world(i).getBlock());
                if (to != null) p.set(i, Rule.carry(p.world(i), to, t.states()), true);
            }
            for (Rule rule : t.rules()) {
                for (int i = 0; i < p.size(); i++) {
                    if (p.done(i) || !rule.applies(p, i)) continue;
                    final int at = i;
                    rule.target(p, i, t.aliases())
                            .ifPresent(to -> p.claim(at, Rule.carry(p.world(at), to, t.states())));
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
