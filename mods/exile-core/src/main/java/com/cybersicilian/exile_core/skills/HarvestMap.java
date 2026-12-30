package com.cybersicilian.exile_core.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;

/** Carry the survey on the map. Other readers see the same pins and last observed growth. */
final class HarvestMap {
    private static final String KEY = "exile_patch_v1";
    private HarvestMap() {}

    static boolean mark(ServerPlayer p, BlockPos pos, ItemStack held, BlockState plant) {
        var level = p.serverLevel();
        var map = held.is(Items.MAP) ? MapItem.create(level, pos.getX(), pos.getZ(), (byte) 0, true, false) : held;
        var saved = MapItem.getSavedData(map, level);
        if (saved == null || !ChartPerks.covers(saved, level, pos)) return false;
        var id = Long.toString(pos.asLong());
        var pins = map.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
        if (pins.size() >= 64 && !pins.contains(id)) return false;
        pins.putString(id, BuiltInRegistries.BLOCK.getKey(plant.getBlock()).toString());
        CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> tag.put(KEY, pins));
        draw(p, map, pins);
        if (map != held) {
            if (!p.getAbilities().instabuild) held.shrink(1);
            if (held.isEmpty()) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, map);
            else PerkAction.give(p, map);
        }
        return true;
    }

    static void refresh(ServerPlayer p) {
        for (ItemStack held : p.getHandSlots()) {
            if (!held.is(Items.FILLED_MAP)) continue;
            var data = held.get(DataComponents.CUSTOM_DATA);
            if (data != null && data.contains(KEY)) draw(p, held, data.copyTag().getCompound(KEY));
        }
    }

    private static void draw(ServerPlayer p, ItemStack map, CompoundTag pins) {
        var level = p.serverLevel();
        var saved = MapItem.getSavedData(map, level);
        if (saved == null || saved.dimension != level.dimension()) return;
        for (String key : pins.getAllKeys()) {
            BlockPos pos;
            try { pos = BlockPos.of(Long.parseLong(key)); }
            catch (NumberFormatException ignored) { continue; }
            if (!ChartPerks.covers(saved, level, pos)) continue;
            String progress = "?";
            if (level.hasChunkAt(pos)) {
                var state = level.getBlockState(pos);
                if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(pins.getString(key))) progress = "0%";
                else if (state.getBlock() instanceof CropBlock crop)
                    progress = 100 * crop.getAge(state) / crop.getMaxAge() + "%";
                else if (state.hasProperty(SweetBerryBushBlock.AGE))
                    progress = 100 * state.getValue(SweetBerryBushBlock.AGE) / 3 + "%";
                else progress = "100%";
            }
            var id = net.minecraft.resources.ResourceLocation.tryParse(pins.getString(key));
            if (id == null) continue;
            var name = BuiltInRegistries.BLOCK.get(id).getName().append(" " + progress);
            saved.addDecoration(progress.equals("100%") ? MapDecorationTypes.TARGET_POINT : MapDecorationTypes.TARGET_X,
                    level, "patch_" + key, pos.getX() + .5, pos.getZ() + .5, 180, name);
        }
    }
}
