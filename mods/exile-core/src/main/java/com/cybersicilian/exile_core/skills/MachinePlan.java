package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Two opposite corners. A tracing contains block states only, never machine inventories or owner data. */
final class MachinePlan {
    private static final java.util.List<net.minecraft.world.level.block.state.properties.Property<?>> ORIENTATION =
            java.util.List.of(BlockStateProperties.FACING, BlockStateProperties.HORIZONTAL_FACING,
                    BlockStateProperties.AXIS, BlockStateProperties.HORIZONTAL_AXIS);
    private static final int LIMIT = 4096;
    private record Corner(ResourceKey<Level> dimension, BlockPos pos, long expires) {}
    private static final Map<ServerPlayer, Corner> corners = new WeakHashMap<>();

    private MachinePlan() {}

    static void trace(ServerPlayer p, BlockPos end, ItemStack map) {
        var level = p.serverLevel();
        Corner start = corners.remove(p);
        if (start == null || start.dimension() != level.dimension() || start.expires() < level.getGameTime()) {
            int window = ExileSkills.has(p, EngineeringWavePerks.BLUEPRINTS) ? 2400 : 1200;
            corners.put(p, new Corner(level.dimension(), end.immutable(), level.getGameTime() + window));
            Cue.mark(p, end);
            return;
        }
        BlockPos low = BlockPos.min(start.pos(), end), high = BlockPos.max(start.pos(), end);
        BlockPos span = high.subtract(low);
        int width = span.getX() + 1, height = span.getY() + 1, depth = span.getZ() + 1;
        if (width > 32 || height > 32 || depth > 32 || width * height * depth > LIMIT
                || !level.hasChunksAt(low, high)) {
            Cue.no(p, end);
            return;
        }
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        int[] layout = new int[width * height * depth];
        int machines = 0, count = 0;
        for (int y = 0; y < height; y++) for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) {
            BlockPos pos = low.offset(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getBlock().asItem() == net.minecraft.world.item.Items.AIR) continue;
            if (EngineeringWavePerks.isMachine(state) || level.getBlockEntity(pos) != null) machines++;
            int id = palette.computeIfAbsent(state, unused -> palette.size());
            if (id >= 256) {
                Cue.no(p, end);
                return;
            }
            layout[count++] = cell(id, x, y, z);
        }
        if (machines == 0) {
            Cue.no(p, end);
            return;
        }
        ItemStack plan = EngineeringWavePerks.makeBlueprint(low, machines);
        ListTag states = new ListTag();
        palette.keySet().forEach(state -> states.add(NbtUtils.writeBlockState(state)));
        int[] cells = java.util.Arrays.copyOf(layout, count);
        CustomData.update(DataComponents.CUSTOM_DATA, plan, data -> {
            data.put("palette", states);
            data.putIntArray("cells", cells);
        });
        if (!p.getAbilities().instabuild) map.shrink(1);
        if (!p.getInventory().add(plan)) p.drop(plan, false);
        Cue.done(level, end);
    }

    static int cell(int id, int x, int y, int z) { return id << 24 | x << 16 | y << 8 | z; }

    static void show(ServerPlayer p, BlockPos origin, ItemStack plan) {
        if (!NicheActs.rationed(p, "machine_plan", 5)) return;
        CompoundTag data = plan.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        ListTag states = data.getList("palette", Tag.TAG_COMPOUND);
        int[] cells = data.getIntArray("cells");
        if (cells.length == 0 || cells.length > LIMIT || states.size() > 256) {
            Cue.no(p, origin);
            return;
        }
        BlockState[] palette = new BlockState[states.size()];
        int shown = 0;
        for (int cell : cells) {
            int id = cell >>> 24, x = cell >> 16 & 255, y = cell >> 8 & 255, z = cell & 255;
            if (id >= palette.length || x >= 32 || y >= 32 || z >= 32) {
                Cue.no(p, origin);
                return;
            }
            if (palette[id] == null) palette[id] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), states.getCompound(id));
            BlockState state = palette[id];
            BlockPos pos = origin.offset(x, y, z);
            if (!p.level().isLoaded(pos) || state.isAir()) {
                Cue.no(p, pos);
                return;
            }
            BlockState actual = p.level().getBlockState(pos);
            if (matches(state, actual)) continue;
            if (!actual.canBeReplaced()) Cue.no(p, pos);
            Cue.want(p, pos, state.getBlock());
            if (++shown == 12) break;
        }
        if (shown == 0) Cue.done(p.serverLevel(), origin);
    }

    private static boolean matches(BlockState state, BlockState actual) {
        if (!actual.is(state.getBlock())) return false;
        for (var property : ORIENTATION) {
            if (state.hasProperty(property) && !state.getValue(property).equals(actual.getValue(property))) return false;
        }
        return true;
    }
}
