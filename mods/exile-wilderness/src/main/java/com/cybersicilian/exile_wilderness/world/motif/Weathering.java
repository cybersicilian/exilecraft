package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceStage;
import com.cybersicilian.exile_core.world.structure.PieceStages;
import com.cybersicilian.exile_core.world.structure.PieceView;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Other mods' monotone masonry structures, weathered as they are placed (Ian, 2026-12-12: "bridges and other structures
 * should get some aesthetic improvements please"; #3434). A crypt of 35,000 identical stone bricks reads as a texture
 * fill; a share of them cracked, and mossier toward the foot of each piece, reads as a building that stood out there.
 *
 * <p>Only templates named in the tables are touched, by id prefix ({@link PieceStages#template()}), so the pack's own
 * towns and landmarks keep the look they were built with. Data: {@code data/<ns>/exile/weathering/*.json}, merged in
 * file order:
 * <pre>{ "templates": ["nova_structures:bunker/", "fossilslegacy:mayan_city/"],
 *   "rules": { "minecraft:stone_bricks": [ { "to": "minecraft:cracked_stone_bricks", "chance": 0.15 },
 *                                          { "to": "minecraft:mossy_stone_bricks", "chance": 0.08, "damp": true } ] } }</pre>
 * A {@code damp} rule is twice as likely in the lowest quarter of the piece and half as likely above it. The roll is a
 * hash of the block's world position, so every chunk of a piece agrees and a regenerated chunk looks the same. Shared
 * properties (facing, half, wall arms) carry over. Runs after the motifs, as a stage of {@link PieceStages}.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class Weathering extends SimpleJsonResourceReloadListener {
    /** After the decor motifs. */
    public static final int ORDER = PieceStages.MOTIFS + 10;
    private static final Weathering INSTANCE = new Weathering();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private record Change(Block to, float chance, boolean damp) {
    }

    private record Table(List<String> templates, Map<Block, List<Change>> rules) {
        static final Table EMPTY = new Table(List.of(), Map.of());

        boolean covers(ResourceLocation id) {
            String s = id.toString();
            for (String prefix : templates) {
                if (s.startsWith(prefix)) return true;
            }
            return false;
        }
    }

    private volatile Table table = Table.EMPTY;

    private Weathering() {
        super(new Gson(), "exile/weathering");
    }

    public static void register() {
        PieceStages.register(ORDER, STAGE);
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<String> templates = new ArrayList<>();
        Map<Block, List<Change>> rules = new HashMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("templates")) {
                    GsonHelper.getAsJsonArray(o, "templates").forEach(t -> templates.add(t.getAsString()));
                }
                if (o.has("rules")) {
                    GsonHelper.getAsJsonObject(o, "rules").entrySet().forEach(e -> block(e.getKey()).ifPresent(from -> {
                        List<Change> list = rules.computeIfAbsent(from, b -> new ArrayList<>());
                        e.getValue().getAsJsonArray().forEach(r -> {
                            JsonObject c = r.getAsJsonObject();
                            block(GsonHelper.getAsString(c, "to")).ifPresent(to -> list.add(new Change(to,
                                    GsonHelper.getAsFloat(c, "chance"), GsonHelper.getAsBoolean(c, "damp", false))));
                        });
                    }));
                }
            } catch (RuntimeException ex) {
                ExileWilderness.LOGGER.error("Bad weathering file {}: {}", file, ex.getMessage());
            }
        });
        Map<Block, List<Change>> frozen = new HashMap<>();
        rules.forEach((b, l) -> frozen.put(b, List.copyOf(l)));
        table = new Table(List.copyOf(templates), Map.copyOf(frozen));
        FAILED.clear();
        ExileWilderness.LOGGER.info("Structure weathering: {} template prefixes, {} blocks", templates.size(), frozen.size());
    }

    private static Optional<Block> block(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) return Optional.empty();
        return Optional.of(BuiltInRegistries.BLOCK.get(rl));
    }

    public static final PieceStage STAGE = new PieceStage() {
        @Override
        public boolean wants(List<StructureBlockInfo> infos) {
            Table t = INSTANCE.table;
            ResourceLocation id = PieceStages.template();
            if (t.rules().isEmpty() || id == null || !t.covers(id)) return false;
            for (StructureBlockInfo info : infos) {
                if (t.rules().containsKey(info.state().getBlock())) return true;
            }
            return false;
        }

        @Override
        public void apply(PieceView view) {
            try {
                weather(INSTANCE.table, view);
            } catch (RuntimeException ex) {
                view.discard();
                if (FAILED.add(ex.getClass().getName())) {
                    ExileWilderness.LOGGER.error("Structure weathering failed; pieces keep their blocks", ex);
                }
            }
        }
    };

    private static void weather(Table t, PieceView view) {
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (int i = 0; i < view.size(); i++) {
            int y = view.pos(i).getY();
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        int damp = minY + Math.max(1, (maxY - minY + 1) / 4);
        for (int i = 0; i < view.size(); i++) {
            BlockState state = view.world(i);
            List<Change> changes = t.rules().get(state.getBlock());
            if (changes == null) continue;
            BlockPos pos = view.pos(i);
            float roll = (Mth.getSeed(pos.getX(), pos.getY(), pos.getZ()) >>> 40) / (float) (1L << 24);
            for (Change c : changes) {
                float p = c.damp() ? c.chance() * (pos.getY() < damp ? 2f : 0.5f) : c.chance();
                if (roll < p) {
                    view.set(i, carry(state, c.to()), true);
                    break;
                }
                roll -= p;
            }
        }
    }

    /** {@code to}'s default state with every property {@code from} shares by name and value. */
    private static BlockState carry(BlockState from, Block to) {
        BlockState out = to.defaultBlockState();
        for (Property<?> p : out.getProperties()) {
            Property<?> mine = from.getBlock().getStateDefinition().getProperty(p.getName());
            if (mine != null) out = PieceView.with(out, p.getName(), valueName(mine, from));
        }
        return out;
    }

    private static <T extends Comparable<T>> String valueName(Property<T> p, BlockState s) {
        return p.getName(s.getValue(p));
    }
}
