package com.cybersicilian.exile_core.world.footing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.footing.Footing.Cell;
import com.cybersicilian.exile_core.world.locality.Locality;
import com.cybersicilian.exile_core.world.locality.LocalityTable;
import com.cybersicilian.exile_core.world.structure.PieceStage;
import com.cybersicilian.exile_core.world.structure.PieceStages;
import com.cybersicilian.exile_core.world.structure.PieceView;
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
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * {@link Footing} as a {@link PieceStage}, after the rewrites and traps and before the decor motifs: a judged template's
 * stairs get their headroom and its reachable drops their rails (docs/footing.md, #3631). A rail is Macaw's balcony
 * rail of the piece's most used wood, railed on each side that drops; without one, an open trapdoor of that wood (the
 * motifs' {@code Railings} makes it a balcony where it can), and a fence for a wood with no trapdoor. The piece's wood
 * is read after {@link Locality}, so the rails are local too; a piece with no wood takes its region's first.
 *
 * <p>Data: {@code data/<ns>/exile/footing/*.json}, merged in file order:
 * {@code {"templates": ["exile_command:wayworks_town/"], "clear_headroom": true, "rail": true}}.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class FootingStage extends SimpleJsonResourceReloadListener {
    public static final int ORDER = PieceStages.TRAPS + 20;
    private static final List<String> BALCONY = List.of("mcwstairs:{wood}_balcony", "everycomp:mws/{ns}/{wood}_balcony");
    private static final Direction[] SIDE_DIRS = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};
    private static final FootingStage INSTANCE = new FootingStage();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private record Table(List<String> templates, boolean clear, boolean rail) {
        static final Table EMPTY = new Table(List.of(), false, false);

        boolean covers(ResourceLocation id) {
            String s = id.toString();
            return templates.stream().anyMatch(s::startsWith);
        }
    }

    private volatile Table table = Table.EMPTY;

    private FootingStage() {
        super(new Gson(), "exile/footing");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<String> templates = new ArrayList<>();
        boolean clear = false, rail = false;
        for (JsonElement json : new TreeMap<>(files).values()) {
            JsonObject o = json.getAsJsonObject();
            if (o.has("templates")) o.getAsJsonArray("templates").forEach(t -> templates.add(t.getAsString()));
            if (o.has("clear_headroom")) clear = o.get("clear_headroom").getAsBoolean();
            if (o.has("rail")) rail = o.get("rail").getAsBoolean();
        }
        table = new Table(List.copyOf(templates), clear, rail);
        FAILED.clear();
    }

    public static final PieceStage STAGE = new PieceStage() {
        @Override
        public boolean wants(List<StructureBlockInfo> infos) {
            Table t = INSTANCE.table;
            ResourceLocation id = PieceStages.template();
            return (t.clear() || t.rail()) && id != null && t.covers(id);
        }

        @Override
        public void apply(PieceView view) {
            ResourceLocation id = PieceStages.template();
            try {
                mend(INSTANCE.table, view, id);
            } catch (RuntimeException ex) {
                view.discard();
                if (FAILED.add(String.valueOf(id))) ExileCore.LOGGER.error("Footing failed on {}", id, ex);
            }
        }
    };

    private static void mend(Table table, PieceView view, @Nullable ResourceLocation id) {
        if (view.size() == 0) return;
        int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int i = 0; i < view.size(); i++) {
            BlockPos p = view.pos(i);
            lo[0] = Math.min(lo[0], p.getX()); lo[1] = Math.min(lo[1], p.getY()); lo[2] = Math.min(lo[2], p.getZ());
            hi[0] = Math.max(hi[0], p.getX()); hi[1] = Math.max(hi[1], p.getY()); hi[2] = Math.max(hi[2], p.getZ());
        }
        Footing grid = new Footing(hi[0] - lo[0] + 1, hi[1] - lo[1] + 1, hi[2] - lo[2] + 1);
        Map<String, Integer> woods = new HashMap<>();
        LocalityTable locality = Locality.table();
        for (int i = 0; i < view.size(); i++) {
            BlockPos p = view.pos(i);
            BlockState s = view.world(i);
            grid.set(p.getX() - lo[0], p.getY() - lo[1], p.getZ() - lo[2], cell(s), face(s));
            LocalityTable.Member m = s.isAir() ? null : locality.member(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
            if (m != null && locality.families().get(m.family()).kind() == LocalityTable.Kind.WOOD) woods.merge(m.family(), 1, Integer::sum);
        }
        Footing.Plan plan = grid.plan(true);
        if (table.clear()) {
            for (int[] c : plan.clears()) view.put(new BlockPos(c[0] + lo[0], c[1] + lo[1], c[2] + lo[2]), Blocks.AIR.defaultBlockState());
        }
        if (table.rail() && !plan.rails().isEmpty()) {
            Optional<Block> trapdoor = trapdoor(woods, locality, lo, hi);
            for (Footing.Rail r : plan.rails()) {
                BlockState rail = rail(trapdoor, r.sides());
                if (rail != null) view.put(new BlockPos(r.x() + lo[0], r.y() + lo[1], r.z() + lo[2]), rail);
            }
        }
        if (ExileCore.LOGGER.isDebugEnabled()) {
            ExileCore.LOGGER.debug("Footing {}: {} headroom cleared, {} rails, {} left to report", id, plan.clears().size(),
                    plan.rails().size(), plan.findings().stream().filter(f -> !f.fixed()).count());
        }
    }

    /** The trapdoor of the piece's most used wood, else of its region's first wood, else oak's. */
    private static Optional<Block> trapdoor(Map<String, Integer> woods, LocalityTable locality, int[] lo, int[] hi) {
        List<String> order = new ArrayList<>(woods.keySet());
        order.sort((a, b) -> woods.get(b) - woods.get(a));
        ServerLevel level = PieceStages.level();
        if (level != null) {
            LocalityTable.Region region = Locality.region(level, (lo[0] + hi[0]) / 2, lo[1] + 1, (lo[2] + hi[2]) / 2);
            if (region != null) order.addAll(region.woods());
        }
        order.add("minecraft:oak");
        for (String name : order) {
            LocalityTable.Family f = locality.families().get(name);
            List<String> ids = f != null ? f.ids("trapdoor") : List.of(name + "_trapdoor");
            for (String tid : ids) {
                ResourceLocation rl = ResourceLocation.tryParse(tid);
                if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) return Optional.of(BuiltInRegistries.BLOCK.get(rl));
            }
        }
        return Optional.empty();
    }

    /** A balcony rail railed on {@code sides}; else an open trapdoor panelled toward the first; null for neither. */
    private static @Nullable BlockState rail(Optional<Block> trapdoor, boolean[] sides) {
        if (trapdoor.isEmpty()) return null;
        Optional<Block> balcony = WoodPieces.find(trapdoor.get(), BALCONY);
        if (balcony.isPresent()) {
            BlockState s = balcony.get().defaultBlockState();
            for (int i = 0; i < 4; i++) s = PieceView.with(s, SIDE_DIRS[i].getSerializedName(), Boolean.toString(sides[i]));
            return s;
        }
        for (int i = 0; i < 4; i++) {
            if (!sides[i]) continue;
            // An open trapdoor's panel is on the side opposite its facing.
            return trapdoor.get().defaultBlockState().setValue(TrapDoorBlock.OPEN, true)
                    .setValue(TrapDoorBlock.FACING, SIDE_DIRS[i].getOpposite());
        }
        return null;
    }

    /** What a block is to someone walking ({@link Cell}). */
    static Cell cell(BlockState s) {
        if (s.isAir()) return Cell.AIR;
        Block b = s.getBlock();
        if (b instanceof LiquidBlock) return Cell.FLUID;
        if (b instanceof LadderBlock || b instanceof ScaffoldingBlock) return Cell.LADDER;
        if (b instanceof DoorBlock) return Cell.DOOR;
        if (b instanceof TrapDoorBlock) return Cell.HATCH;
        if (b instanceof FenceBlock || b instanceof WallBlock || b instanceof IronBarsBlock || b instanceof FenceGateBlock) return Cell.GUARD;
        String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (path.endsWith("_balcony") || path.contains("railing")) return Cell.GUARD;
        if (b instanceof StairBlock) return s.getValue(StairBlock.HALF) == Half.BOTTOM ? Cell.STAIR : Cell.HIGH;
        if (b instanceof SlabBlock) {
            SlabType t = s.getValue(SlabBlock.TYPE);
            return t == SlabType.BOTTOM ? Cell.LOW : t == SlabType.TOP ? Cell.HIGH : Cell.SOLID;
        }
        if (b instanceof EntityBlock) return Cell.KEEP;
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.DIRT_PATH)
                || s.is(Blocks.FARMLAND) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.CLAY)) return Cell.GROUND;
        try {
            if (s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) return Cell.PASS;
            return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? Cell.SOLID : Cell.KEEP;
        } catch (RuntimeException e) {
            return Cell.KEEP;   // a modded shape that needs a real level: leave it be
        }
    }

    /** A stair's or door's facing in {@link Footing#SIDES} order; -1 for anything else. */
    static int face(BlockState s) {
        Direction f = s.getBlock() instanceof StairBlock ? s.getValue(StairBlock.FACING)
                : s.getBlock() instanceof DoorBlock ? s.getValue(DoorBlock.FACING) : null;
        if (f == null) return -1;
        return switch (f) {
            case EAST -> 0;
            case SOUTH -> 1;
            case WEST -> 2;
            case NORTH -> 3;
            default -> -1;
        };
    }
}
