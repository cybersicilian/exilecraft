package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.heat.Heat;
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
 */
public final class WorkshopScanner {
    public static final String STORAGE = "storage";
    public static final String COUNTER = "counter";
    public static final String HEAT = "heat";

    private static final Map<String, TagKey<Block>> APPLIANCES = new ConcurrentHashMap<>();

    private WorkshopScanner() {}

    /** The tag that makes a block one of this workshop's appliances. */
    public static TagKey<Block> appliances(String prefix) {
        return APPLIANCES.computeIfAbsent(prefix, p ->
                TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, p + "appliances")));
    }

    /**
     * Joins every appliance touching {@code table}, up to {@code maxBlocks}. {@code isTable} picks this workshop's own
     * tables: a second one joins as a counter.
     */
    public static Workshop.Layout scan(Level level, BlockPos table, String prefix, Predicate<BlockState> isTable,
                                       int maxBlocks, boolean heat) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        TagKey<Block> appliances = appliances(prefix);
        return Workshop.scan(new Pos(table.getX(), table.getY(), table.getZ()), p -> {
            BlockState s = level.getBlockState(cursor.set(p.x(), p.y(), p.z()));
            if (isTable.test(s)) return Set.of(COUNTER);
            if (!s.is(appliances)) return null;
            Set<String> k = kinds(s, prefix);
            if (heat && burning(level, cursor, s)) {
                k = new HashSet<>(k);
                k.add(HEAT);
            }
            return k;
        }, maxBlocks);
    }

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

    /** Lit when it has a lit state, else hot when the heat ladder says so. */
    static boolean burning(Level level, BlockPos pos, BlockState s) {
        if (s.hasProperty(BlockStateProperties.LIT)) return s.getValue(BlockStateProperties.LIT);
        return Heat.at(level, pos).isPresent();
    }

    /** Where ingredients come from: the worker's inventory first, then the workshop's storage. */
    public static List<IItemHandler> sources(Level level, Workshop.Layout workshop, @Nullable Player worker) {
        List<IItemHandler> out = new ArrayList<>();
        if (worker != null) out.add(new PlayerInvWrapper(worker.getInventory()));
        for (Map.Entry<Pos, Set<String>> e : workshop.blocks().entrySet()) {
            if (!e.getValue().contains(STORAGE)) continue;
            Pos p = e.getKey();
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(p.x(), p.y(), p.z()), null);
            if (h != null) out.add(h);
        }
        return out;
    }
}
