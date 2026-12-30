package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * One district's row in the roster's Districts tab (docs/plans/districts.md § 4, #2463): who worked it today, the
 * tool kept on its ground and its wear, today's units, and what it lacks. A lack is a key with an optional number
 * ({@code "dry:12"}); the client words it. Counted only while the district's middle is loaded.
 */
public final class DistrictStatus {
    private DistrictStatus() {}

    /** Report a failed search the worker already made. Opening a panel must not scan all the trees or pit steps. */
    private static final Map<Districts.District, Long> EMPTY = new java.util.WeakHashMap<>();

    static void looked(ServerLevel level, Districts.District d, boolean found) {
        if (found) EMPTY.remove(d);
        else EMPTY.put(d, level.getGameTime());
    }

    public static boolean looking(ServerLevel level, Districts.District d) {
        return !d.paused() && Prospecting.looking(level, d);
    }

    public static boolean empty(ServerLevel level, Districts.District d) {
        Long at = EMPTY.get(d);
        return at != null && at <= level.getGameTime() && level.getGameTime() - at < 2L * DistrictHand.RESCAN;
    }

    /** The row's live columns; {@code tool} is an item id ("" for none), {@code wear} the tool's durability left, 0-100. */
    public record Status(int workers, String tool, int wear, long yield, List<String> lacks) {
        public static final Status NONE = new Status(0, "", 0, 0, List.of());
    }

    public static Optional<ItemStack> sharedTool(ServerLevel level, BlockPos hall, DistrictKind kind) {
        if (!Harvest.shares(kind)) return Optional.empty();
        var wants = DistrictHand.tool(kind);
        var home = com.cybersicilian.exile_command.role.growth.Stamps.townAt(level, hall)
                .map(t -> new com.cybersicilian.exile_command.compat.CommonsRoles.Home(t.id(), t.hall()));
        if (home.isEmpty()) return Optional.empty();
        return CrewDepot.tool(level, home.get(), wants)
                .map(at -> com.cybersicilian.exile_command.compat.CoreStores.borrow(level, at, 0, wants, true))
                .filter(s -> !s.isEmpty());
    }

    public static Status of(ServerLevel level, BlockPos hall, Districts.District d) {
        DistrictHand.Craft craft = DistrictHand.CRAFTS.get(d.kind);
        int[] m = d.cells.middle();
        if (craft == null || !level.shouldTickBlocksAt(new BlockPos(m[0], 0, m[1]))) return Status.NONE;
        long[] today = DistrictYields.today(level, hall, d);
        boolean camp = com.cybersicilian.exile_command.compat.CommonsRoles.townCenter(level, hall).isPresent()
                && com.cybersicilian.exile_command.compat.CommonsBuilding.crewing(level, hall)
                && Harvest.shares(d.kind);
        ItemStack tool = DistrictStock.find(level, d, craft.tool(), camp).map(p -> stack(level, p, craft)).orElse(ItemStack.EMPTY);
        if (tool.isEmpty() && camp) tool = sharedTool(level, hall, d.kind).orElse(ItemStack.EMPTY);
        List<String> lacks = new ArrayList<>();
        if (camp && looking(level, d)) lacks.add("search");
        if (camp && !d.paused() && Prospecting.detour(level, d)) lacks.add("detour");
        if (d.kind == DistrictKind.WOODLOT && !d.plantings().isEmpty()) lacks.add("renew:" + d.plantings().size());
        if (tool.isEmpty() && today[0] == 0) lacks.add("no_tool." + d.kind.id());   // a hand at work carries it
        if (!camp && CoreWork.loaded() && inCrate(level, d).isEmpty()) lacks.add("no_in_crate");
        if (d.kind == DistrictKind.MINE && com.cybersicilian.exile_command.compat.RampsCompat.loaded()
                && !DistrictStock.stairs(level, hall)) {
            lacks.add("no_stairs");      // the ramp falls back to plain steps (#2466)
        }
        if (d.kind == DistrictKind.FIELD) {
            int dry = dry(level, d);
            if (dry > 0) lacks.add("dry:" + dry);
        }
        int wear = tool.isEmpty() || !tool.isDamageableItem() ? 100
                : (int) Math.round(100.0 * (tool.getMaxDamage() - tool.getDamageValue()) / tool.getMaxDamage());
        String id = tool.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(tool.getItem()).toString();
        return new Status((int) today[0], id, wear, today[1], List.copyOf(lacks));
    }

    private static ItemStack stack(ServerLevel level, BlockPos at, DistrictHand.Craft craft) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        if (h == null) return ItemStack.EMPTY;
        for (int i = 0; i < h.getSlots(); i++) if (craft.tool().test(h.getStackInSlot(i))) return h.getStackInSlot(i);
        return ItemStack.EMPTY;
    }

    private static Optional<BlockPos> inCrate(ServerLevel level, Districts.District d) {
        BlockPos[] found = {null};
        d.cells.forEach((x, z) -> {
            if (found[0] != null || !level.hasChunkAt(new BlockPos(x, 0, z))) return;
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
            if (CoreWork.isInCrate(level, p)) found[0] = p;
        });
        return Optional.ofNullable(found[0]);
    }

    /** Farmland in the field with no water reaching it (moisture 0). */
    private static int dry(ServerLevel level, Districts.District d) {
        int[] n = {0};
        d.cells.forEach((x, z) -> {
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) return;
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof FarmBlock)) s = level.getBlockState(p = p.below());   // under a crop
            if (s.getBlock() instanceof FarmBlock && s.getValue(FarmBlock.MOISTURE) == 0) n[0]++;
        });
        return n[0];
    }
}
