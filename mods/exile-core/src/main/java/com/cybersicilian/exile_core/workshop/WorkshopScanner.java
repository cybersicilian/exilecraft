package com.cybersicilian.exile_core.workshop;

import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.FluidTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerInvWrapper;

/**
 * A workshop table's view of its workshop (docs/workshops.md). Each workshop has a tag prefix ({@code kitchen/}, or
 * {@code workshop/<domain>/}): a block is an appliance when it is in {@code exile_core:<prefix>appliances}, and its
 * kinds are the {@code exile_core:<prefix><kind>} tags it is in, so any mod's block joins by tag alone. An appliance in
 * no kind tag is a counter. With {@code heat} on, an appliance that is burning (a lit campfire or furnace, or anything
 * {@link Heat} reads as hot) also counts as kind {@value #HEAT}, so a recipe can ask for a fire in the room.
 *
 * <p>The world around an appliance adds conditions (docs/workshops-in-the-world.md, #1159), kinds starting with
 * {@code @} that only boosts read: {@value #WATER} when it touches water, a filled water cauldron or a block in
 * {@code exile_core:water_sources} (Macaw's kitchen sinks, as Terraria's sink counts as water, #2187), and
 * {@code @heat/<rung>} for a burning one, at its {@link HeatLevel} ({@code @heat/fire} for a plain lit fire).
 *
 * <p>Appliances in the table's room join too, wherever they stand in it ({@link #sameRoom}), with whatever touches
 * them: a kitchen or apothecary need not be one unbroken chain. Only an enclosed room of at most
 * {@value #ROOM_MAX_VOLUME} cells counts; in the open, or in a hall bigger than that, the touching chain alone does.
 *
 * <p>An electric appliance (the electrolysis cell, #2294) whose wire covers a tick of its draw also counts as kind
 * {@value #POWER}, so a recipe can ask for current the way it asks for a fire.
 */
public final class WorkshopScanner {
    public static final String STORAGE = "storage";
    public static final String COUNTER = "counter";
    public static final String HEAT = "heat";
    public static final String POWER = "power";
    public static final String WATER = Workshop.CONDITION + "water";
    /** The biggest room (in open cells) whose appliances all join: a kitchen, a lab, a hall of one, not a cathedral. */
    public static final int ROOM_MAX_VOLUME = 1024;
    /** Blocks that count as water beside an appliance: the kept sinks (#2187). */
    public static final TagKey<Block> WATER_SOURCES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "water_sources"));

    private static final Map<String, TagKey<Block>> APPLIANCES = new ConcurrentHashMap<>();

    private WorkshopScanner() {}

    /** The tag that makes a block one of this workshop's appliances. */
    public static TagKey<Block> appliances(String prefix) {
        return APPLIANCES.computeIfAbsent(prefix, p ->
                TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, p + "appliances")));
    }

    /**
     * Joins every appliance touching {@code table} or standing in its room, up to {@code maxBlocks}. {@code isTable} picks this workshop's own
     * tables: a second one joins as a counter.
     */
    public static Workshop.Layout scan(Level level, BlockPos table, String prefix, Predicate<BlockState> isTable,
                                       int maxBlocks, boolean heat) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        TagKey<Block> appliances = appliances(prefix);
        List<Pos> room = sameRoom(level, table, s -> s.is(appliances) || isTable.test(s));
        return Workshop.scan(new Pos(table.getX(), table.getY(), table.getZ()), room, p -> {
            BlockState s = level.getBlockState(cursor.set(p.x(), p.y(), p.z()));
            if (isTable.test(s)) return Set.of(COUNTER);
            if (!s.is(appliances)) return null;
            if (prefix.equals("workshop/smithy/") && s.is(com.cybersicilian.exile_core.alchemy.AlchemyRegistry.CAULDRON.get())
                    && !com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity.isWaterBath(level, cursor)) return null;
            Set<String> k = new HashSet<>(kinds(s, prefix));
            if (heat && burning(level, cursor, s)) {
                k.add(HEAT);
                k.add(Workshop.CONDITION + "heat/" + Heat.at(level, cursor).orElse(HeatLevel.FIRE).id());
            }
            if (level.getBlockEntity(cursor) instanceof ApplianceBlockEntity a && a.powered()) k.add(POWER);
            if (wet(level, cursor)) k.add(WATER);
            return k;
        }, maxBlocks);
    }

    /**
     * The room around {@code at} of a workshop with no table (the apothecary, the carpenter's shop, the textile room):
     * the domain's appliances touching it, or touching one that does, or in the same room, up to its {@code max_blocks}. {@code at} may be any
     * block of the room; it is not listed itself.
     */
    public static Workshop.Layout room(Level level, BlockPos at, String domain) {
        WorkshopDomains.Domain d = WorkshopDomains.INSTANCE.get(domain);
        return scan(level, at, d.prefix(), s -> false, d.maxBlocks(), false);
    }

    /**
     * The blocks of {@code at}'s room that pass {@code joins}: its open cells and the shell around them (floor, walls,
     * ceiling), so a shelf set in the wall or an oven built into it counts. None when the room is not enclosed within
     * {@link #ROOM_MAX_VOLUME}.
     */
    static List<Pos> sameRoom(Level level, BlockPos at, Predicate<BlockState> joins) {
        RoomScan.Room room = RoomSummaries.roomAround(level, at, ROOM_MAX_VOLUME);
        if (room == null || !room.enclosed()) return List.of();
        Set<Pos> checked = new HashSet<>();
        List<Pos> out = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Pos p : room.interior()) {
            for (Direction d : SHELL) {
                Pos n = d == null ? p : p.offset(d.getStepX(), d.getStepY(), d.getStepZ());
                if (checked.add(n) && joins.test(level.getBlockState(cursor.set(n.x(), n.y(), n.z())))) out.add(n);
            }
        }
        return out;
    }

    /** A room cell itself (null) and its six faces. */
    private static final Direction[] SHELL = {null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    static Set<String> kinds(BlockState s, String prefix) {
        String all = prefix + "appliances";
        Set<String> k = s.getTags()
                .filter(t -> t.location().getNamespace().equals(ExileCore.MODID))
                .map(t -> t.location().getPath())
                .filter(p -> p.startsWith(prefix) && !p.equals(all) && p.indexOf('/', prefix.length()) < 0)
                .map(p -> p.substring(prefix.length()))
                .collect(Collectors.toSet());
        return k.isEmpty() ? Set.of(COUNTER) : k;
    }

    /** Touching water: a water source or flowing water on a face, a filled water cauldron, or a sink. */
    static boolean wet(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.getFluidState(n).is(FluidTags.WATER)) return true;
            BlockState s = level.getBlockState(n);
            if (s.is(Blocks.WATER_CAULDRON) && s.getValue(LayeredCauldronBlock.LEVEL) > 0) return true;
            if (s.is(WATER_SOURCES)) return true;
        }
        return false;
    }

    /** Lit when it has a lit state, else hot when the heat ladder says so. */
    public static boolean burning(Level level, BlockPos pos, BlockState s) {
        if (s.hasProperty(BlockStateProperties.LIT)) return s.getValue(BlockStateProperties.LIT);
        return Heat.at(level, pos).isPresent();
    }

    /**
     * Where ingredients come from: the worker's inventory first, then the <i>in</i> Work Crates touching the table
     * ({@code table}, #1160), then the workshop's storage, then the stockpiles in the workshop's span, top layer first
     * (a kitchen's pumpkins and melons, a lab's stone; the same stockpile reading as the stump's, #167), then the parts
     * pouches lying in any of those.
     */
    public static List<IItemHandler> sources(Level level, Workshop.Layout workshop, @Nullable Player worker, @Nullable BlockPos table) {
        List<IItemHandler> out = new ArrayList<>();
        if (worker != null) out.add(new PlayerInvWrapper(worker.getInventory()));
        if (table != null && level instanceof ServerLevel sl) out.add(WorkCrates.supply(sl, table));
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (Map.Entry<Pos, Set<String>> e : workshop.blocks().entrySet()) {
            Pos p = e.getKey();
            x0 = Math.min(x0, p.x()); y0 = Math.min(y0, p.y()); z0 = Math.min(z0, p.z());
            x1 = Math.max(x1, p.x()); y1 = Math.max(y1, p.y()); z1 = Math.max(z1, p.z());
            if (!e.getValue().contains(STORAGE)) continue;
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(p.x(), p.y(), p.z()), null);
            if (h != null) out.add(h);
        }
        if (table != null) {
            x0 = Math.min(x0, table.getX()); y0 = Math.min(y0, table.getY()); z0 = Math.min(z0, table.getZ());
            x1 = Math.max(x1, table.getX()); y1 = Math.max(y1, table.getY()); z1 = Math.max(z1, table.getZ());
        }
        if (x0 <= x1) {   // the workshop's span, a block wider each way so a stockpile against its wall counts
            out.add(com.cybersicilian.exile_core.storage.StockpileCells.in(level,
                    new BlockPos(x0 - 1, y0 - 1, z0 - 1), new BlockPos(x1 + 1, y1 + 1, z1 + 1)));
        }
        return com.cybersicilian.exile_core.storage.pouch.Pouches.withPouches(out);   // and the parts pouches in any of them
    }
}
