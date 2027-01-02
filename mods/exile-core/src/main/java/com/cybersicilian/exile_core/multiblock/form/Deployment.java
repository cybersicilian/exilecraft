package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormSearch;
import com.cybersicilian.exile_core.storage.nearby.NearbySupplies;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A one-use frame. The matched blocks become the vehicle, so no formed controller can restore them later. */
final class Deployment {
    private Deployment() {}

    static boolean launch(ServerLevel level, BlockPos struck, ServerPlayer player, MultiblockDefinition def,
                          FormSearch.Placement placement) {
        var job = def.section("deployment");
        if (!job.has("entity") || !job.has("parts")) return false;
        var id = ResourceLocation.tryParse(job.get("entity").getAsString());
        if (id == null) return false;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null) return false;
        BlockPos center = struck.offset(placement.cx(), placement.cy(), placement.cz());
        Map<BlockPos, BlockState> frame = new LinkedHashMap<>();
        frame.put(center, level.getBlockState(center));
        for (var cell : def.pattern().cells(placement.rotation())) {
            BlockPos at = center.offset(cell.dx(), cell.dy(), cell.dz());
            frame.put(at, level.getBlockState(at));
        }
        for (var entry : frame.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)
                    || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) {
                Cue.no(player, pos, Why.OWNED);
                return false;
            }
        }
        Map<Item, Integer> bill = new LinkedHashMap<>();
        for (var entry : job.getAsJsonObject("parts").entrySet()) {
            ResourceLocation key = ResourceLocation.tryParse(entry.getKey());
            int count = entry.getValue().getAsInt();
            if (key == null || count <= 0 || count > 4096) return false;
            Item item = BuiltInRegistries.ITEM.getOptional(key).orElse(null);
            if (item == null || bill.put(item, count) != null) return false;
        }
        if (!level.getBlockState(center.below()).isFaceSturdy(level, center.below(), net.minecraft.core.Direction.UP)) {
            Cue.no(player, center, Why.PLACE);
            return false;
        }
        Entity vehicle = type.create(level);
        if (vehicle == null) return false;
        vehicle.moveTo(center.getX() + .5, center.getY(), center.getZ() + .5, placement.rotation() * 90f, 0);
        var box = vehicle.getBoundingBox();
        if (!level.getWorldBorder().isWithinBounds(box) || !level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) return false;
        try (var nearby = new NearbySupplies(player)) {
            if (!player.isCreative()) {
                for (var part : bill.entrySet()) {
                    Item item = part.getKey();
                    int have = player.getInventory().items.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
                    int missing = Math.max(0, part.getValue() - have);
                    if (!nearby.reserve(s -> s.is(item) && s.getComponentsPatch().isEmpty(), missing)) {
                        Cue.want(player, center, new ItemStack(item, missing));
                        return false;
                    }
                    part.setValue(part.getValue() - missing);
                }
            }
            for (var entry : frame.entrySet()) {
                if (level.getBlockState(entry.getKey()) != entry.getValue()) return false;
            }
            // Suppress neighbour updates until the site is committed. Restore every cell on a failed spawn.
            for (BlockPos pos : frame.keySet()) {
                if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), FormService.QUIET)) {
                    restore(level, frame);
                    return false;
                }
            }
            if (!level.noCollision(vehicle) || !level.addFreshEntity(vehicle)) {
                restore(level, frame);
                Cue.no(player, center, Why.PLACE);
                return false;
            }
            if (!player.isCreative()) {
                bill.forEach((item, count) -> {
                    int left = count;
                    for (ItemStack stack : player.getInventory().items) {
                        if (!stack.is(item)) continue;
                        int take = Math.min(left, stack.getCount());
                        stack.shrink(take);
                        left -= take;
                        if (left == 0) break;
                    }
                });
                player.getInventory().setChanged();
            }
            nearby.commit();
        }
        frame.forEach((pos, state) -> level.updateNeighborsAt(pos, state.getBlock()));
        return true;
    }

    private static void restore(ServerLevel level, Map<BlockPos, BlockState> frame) {
        frame.forEach((pos, state) -> level.setBlock(pos, state, FormService.QUIET));
    }
}
