package com.cybersicilian.exile.compat.minetorio;

import com.cybersicilian.exile.compat.filters.ItemRules;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.depot.EjectorBlockEntity;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.projectreddog.minetorio.storage.ChestBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Create depots and weighted ejectors as the ends of MineTorio's logistic robots (#2369, #3399): one {@link DepotEnd}
 * per depot position, kept while the depot stands and says the same thing. Read by the two mixins in
 * {@code mixin/minetorio} ({@code DepotEndRoboportMixin} lists them in a roboport's range, {@code DepotEndRobotMixin}
 * answers a robot's source or destination with them). Server side only; cleared when the server stops.
 */
public final class DepotEnds {
    private static final Map<ResourceKey<Level>, Map<Long, DepotEnd>> ENDS = new HashMap<>();

    private DepotEnds() {}

    /** A Create depot or weighted ejector stands here (loaded). */
    public static boolean isDepot(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && isDepot(level.getBlockEntity(pos));
    }

    private static boolean isDepot(@Nullable BlockEntity be) {
        return be instanceof DepotBlockEntity || be instanceof EjectorBlockEntity;
    }

    /**
     * What the depot here asks for: the filter item of a filtered Create funnel that takes from it (a funnel beside it,
     * facing away from it, extracting), or empty for an unfiltered depot, which provides. {@code null} when the depot
     * should stay off the network: its funnel holds a blank filter. Resolve configured rules after gathering providers.
     */
    @Nullable
    public static ItemStack read(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos at = pos.relative(d);
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof FunnelBlock) || !state.getValue(FunnelBlock.EXTRACTING)) continue;
            if (AbstractFunnelBlock.getFunnelFacing(state) != d) continue;
            FilteringBehaviour filtering = BlockEntityBehaviour.get(level, at, FilteringBehaviour.TYPE);
            ItemStack filter = filtering == null ? ItemStack.EMPTY : filtering.getFilter();
            if (filter.isEmpty()) continue;
            if (filter.getItem() instanceof FilterItem && !ItemRules.configured(filter)) return null;
            return filter.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }

    /** The end at this position, or {@code null} where no depot stands or it stays off the network. */
    @Nullable
    public static DepotEnd at(ServerLevel level, BlockPos pos) {
        Map<Long, DepotEnd> ends = ENDS.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        long key = pos.asLong();
        ItemStack wanted = isDepot(level, pos) ? read(level, pos) : null;
        DepotEnd known = ends.get(key);
        if (known != null && wanted != null && known.matches(wanted)) return known;
        if (known != null) {
            known.retire();
            ends.remove(key);
        }
        if (wanted == null) return null;
        DepotEnd end = new DepotEnd(level, pos, wanted);
        ends.put(key, end);
        return end;
    }

    /** The depot ends in a roboport's logistic area (its bounds widened by 25, as MineTorio scans for chests). */
    public static List<ChestBlockEntity> inArea(ServerLevel level, BoundingBox area) {
        List<ChestBlockEntity> found = new ArrayList<>();
        for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
            for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (!isDepot(be) || pos.getX() < area.minX() || pos.getX() > area.maxX()
                            || pos.getZ() < area.minZ() || pos.getZ() > area.maxZ()) continue;
                    DepotEnd end = at(level, pos);
                    if (end != null) found.add(end);
                }
            }
        }
        return found;
    }

    public static void clear() {
        ENDS.clear();
    }
}
