package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonObject;
import com.projectreddog.minetorio.blueprint.Blueprint;
import com.projectreddog.minetorio.blueprint.BlueprintInfo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Exile multiblock definitions as MineTorio blueprints (#2376, docs/multiblocks.md § Plans). The layout is the pure
 * {@link BlockPlan}; this class only reads the registries and writes MineTorio's unpacked blueprint tag:
 * {@code {Size:[x,y,z], Facing, Blocks:[{Pos:[x,y,z], State}]}}, which its preview, stamping and ghosts read as they
 * read a captured one. Only this class and {@code client/PlanPreview} name MineTorio types.
 */
public final class PlanBlueprints {
    /** A pattern is written front to the south, so a builder facing north sees its front: no turn when stamped so. */
    private static final int WRITTEN_FACING = Direction.NORTH.get2DDataValue();
    /** MineTorio's own blueprint item spends this much time a tick stamping before queueing the rest. */
    private static final long STAMP_BUDGET_NANOS = 15_000_000L;

    private PlanBlueprints() {}

    /** Every definition a plan can show (complete with the default blocks), in id order. */
    public static List<ResourceLocation> offered() {
        List<ResourceLocation> out = new ArrayList<>();
        for (ResourceLocation id : MultiblockTable.INSTANCE.ids()) {
            if (plan(id, b -> 0).filter(BlockPlan::complete).isPresent()) out.add(id);
        }
        out.sort(Comparator.comparing(ResourceLocation::toString));
        return out;
    }

    /** The definition after {@code current} in {@link #offered()}, wrapping round; the first when current isn't offered. */
    public static Optional<ResourceLocation> next(ResourceLocation current) {
        List<ResourceLocation> all = offered();
        if (all.isEmpty()) return Optional.empty();
        int at = current == null ? -1 : all.indexOf(current);
        return Optional.of(all.get((at + 1) % all.size()));
    }

    /** A definition laid out, choosing blocks by what the builder carries ({@code b -> 0} for the defaults). */
    public static Optional<BlockPlan> plan(ResourceLocation id, ToIntFunction<String> carried) {
        return MultiblockTable.INSTANCE.get(id).map(def -> BlockPlan.of(def.pattern(), controllerBlock(def),
                PlanBlueprints::tagMembers, PlanBlueprints::known, carried));
    }

    /** A definition's plan as a MineTorio blueprint tag, labelled with its name; empty when it is incomplete. */
    public static Optional<CompoundTag> blueprint(ResourceLocation id, String label, ToIntFunction<String> carried) {
        return plan(id, carried).filter(BlockPlan::complete).map(p -> {
            CompoundTag tag = blueprint(p);
            BlueprintInfo.set(tag, BlueprintInfo.cleanLabel(label), "", List.of());
            return tag;
        });
    }

    static CompoundTag blueprint(BlockPlan plan) {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Size", new int[]{plan.sizeX(), plan.sizeY(), plan.sizeZ()});
        tag.putInt("Facing", WRITTEN_FACING);
        ListTag blocks = new ListTag();
        Map<String, CompoundTag> states = new HashMap<>();
        for (BlockPlan.Cell c : plan.cells()) {
            CompoundTag block = new CompoundTag();
            block.putIntArray("Pos", new int[]{c.x(), c.y(), c.z()});
            block.put("State", states.computeIfAbsent(c.block(), PlanBlueprints::stateOf).copy());
            blocks.add(block);
        }
        tag.put("Blocks", blocks);
        return tag;
    }

    /**
     * Places a plan as MineTorio ghosts at a clicked spot, with the blocks the player carries most of; the player
     * fills them by hand, or construction robots do. Returns how many blocks it plans, or empty when it can't.
     */
    public static Optional<Integer> stamp(ServerLevel level, ResourceLocation id, String label, BlockPos at,
                                          Direction facing, Player player) {
        Map<String, Integer> bag = carried(player);
        return blueprint(id, label, b -> bag.getOrDefault(b, 0)).map(tag -> {
            Blueprint.stamp(level, tag, at, facing, false, player, STAMP_BUDGET_NANOS);
            return Blueprint.count(tag);
        });
    }

    /** How many of each block (by id) the player's inventory holds as items. */
    static Map<String, Integer> carried(Player player) {
        Map<String, Integer> out = new HashMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof BlockItem bi) {
                out.merge(BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString(), stack.getCount(), Integer::sum);
            }
        }
        return out;
    }

    /** The controller block of a definition whose pattern has no key for its controller cell: {@code properties.plan.controller}. */
    static Optional<String> controllerBlock(MultiblockDefinition def) {
        JsonObject plan = def.section("plan");
        return plan.has("controller") ? Optional.of(plan.get("controller").getAsString()) : Optional.empty();
    }

    private static List<String> tagMembers(String tag) {
        ResourceLocation rl = ResourceLocation.tryParse(tag);
        if (rl == null) return List.of();
        List<String> out = new ArrayList<>();
        for (Holder<Block> h : BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, rl))) {
            h.unwrapKey().ifPresent(k -> out.add(k.location().toString()));
        }
        return out;
    }

    private static boolean known(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl);
    }

    private static CompoundTag stateOf(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Block block = rl == null ? null : BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
        if (block == null) throw new IllegalArgumentException("no block " + id);
        return NbtUtils.writeBlockState(block.defaultBlockState());
    }
}
